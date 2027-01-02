package com.cloudflow.auth.desktop;

import com.cloudflow.auth.desktop.dto.DesktopReleaseCreateDTO;
import com.cloudflow.auth.desktop.dto.DesktopReleaseStatusDTO;
import com.cloudflow.auth.desktop.entity.SysDesktopRelease;
import com.cloudflow.auth.desktop.mapper.SysDesktopReleaseMapper;
import com.cloudflow.auth.desktop.service.DesktopInstallerFileStore;
import com.cloudflow.auth.desktop.service.DesktopInstallerFileValidator;
import com.cloudflow.auth.desktop.service.DesktopInstallerInspection;
import com.cloudflow.auth.desktop.service.DesktopReleaseService;
import com.cloudflow.auth.desktop.vo.DesktopInstallerUploadVO;
import com.cloudflow.auth.desktop.vo.DesktopReleaseCheckVO;
import com.cloudflow.auth.desktop.vo.DesktopReleaseVO;
import com.cloudflow.auth.domain.SysFile;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 私有化 Windows 桌面客户端发布、魔数校验、双模式升级与受限流式下载单元测试（V2-DESK-03 / V2-DESK-04，纯内存零外部依赖）。
 */
class DesktopReleaseServiceTest {

    @TempDir
    Path tempDir;

    private InMemoryDesktopReleaseMapper releaseMapper;
    private InMemoryInstallerFileStore fileStore;
    private DesktopReleaseService service;

    @BeforeEach
    void setUp() {
        releaseMapper = new InMemoryDesktopReleaseMapper();
        fileStore = new InMemoryInstallerFileStore(tempDir);
        DesktopInstallerFileValidator validator = new DesktopInstallerFileValidator();
        service = new DesktopReleaseService(releaseMapper, validator, fileStore);
        UserContext.setTenantId(100000L);
        UserContext.setUserId(1L);
        UserContext.setUserName("admin");
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void uploadValidatesMagicBytesComputesSha256AndStreamsPublishedDownloadOnly() {
        // 1. 伪造扩展名（非 OLE2 魔数的 .msi）必须被拦截
        MultipartFile fakeMsi = new InMemoryMultipartFile(
                "fake-installer.msi",
                "NOT_A_REAL_MSI_PAYLOAD".getBytes());
        assertThrows(ServiceException.class, () -> service.uploadInstaller(fakeMsi));

        // 2. 合法 MSI 魔数（D0 CF 11 E0）上传成功并自动计算 64 位 SHA-256
        byte[] validMsiBytes = new byte[] {
            (byte) 0xD0, (byte) 0xCF, (byte) 0x11, (byte) 0xE0,
            (byte) 0xA1, (byte) 0xB1, (byte) 0x1A, (byte) 0xE1,
            0x01, 0x02, 0x03, 0x04
        };
        MultipartFile realMsi = new InMemoryMultipartFile(
                "CloudFlow_Pro_2.0.0_x64.msi",
                validMsiBytes);
        DesktopInstallerUploadVO uploaded = service.uploadInstaller(realMsi);
        assertNotNull(uploaded.getFileId());
        assertEquals("MSI", uploaded.getInstallerType());
        assertEquals(validMsiBytes.length, uploaded.getFileSizeBytes());
        assertEquals(64, uploaded.getPackageSha256().length());

        // 3. 以草稿状态创建时不允许公开下载
        DesktopReleaseCreateDTO draftDto = new DesktopReleaseCreateDTO();
        draftDto.setArch("x64");
        draftDto.setInstallerType("MSI");
        draftDto.setVersionCode(210);
        draftDto.setVersionName("2.1.0");
        draftDto.setForceUpdateFlag(0);
        draftDto.setMinSupportedVersionCode(100);
        draftDto.setDownloadFileId(uploaded.getFileId());
        draftDto.setReleaseNotes("新增原生强提醒与私有化自动更新");
        draftDto.setStatus("DRAFT");
        DesktopReleaseVO draftVo = service.createRelease(draftDto);
        assertEquals("DRAFT", draftVo.getStatus());

        CapturedServletResponse draftResponse = new CapturedServletResponse();
        assertThrows(ServiceException.class,
                () -> service.streamReleaseDownload(draftVo.getReleaseId(), draftResponse.asHttpServletResponse()));

        // 4. 切换为 PUBLISHED 后可流式下载，且附带精确 SHA-256 响应头与字节内容一致
        DesktopReleaseStatusDTO publishReq = new DesktopReleaseStatusDTO();
        publishReq.setStatus("PUBLISHED");
        publishReq.setVersion(draftVo.getVersion());
        DesktopReleaseVO published = service.updateReleaseStatus(draftVo.getReleaseId(), publishReq);
        assertEquals("PUBLISHED", published.getStatus());

        CapturedServletResponse downloadResponse = new CapturedServletResponse();
        service.streamReleaseDownload(published.getReleaseId(), downloadResponse.asHttpServletResponse());
        assertEquals(uploaded.getPackageSha256(), downloadResponse.getHeader("X-Package-Sha256"));
        assertArrayEquals(validMsiBytes, downloadResponse.toByteArray());
    }

    @Test
    void checkLatestSupportsOptionalForceMinThresholdAndRollbackOnDisable() {
        String validSha = "a".repeat(64);

        // 平台全局版本 2.0.0（提示更新，最低兼容 100）
        DesktopReleaseCreateDTO v200 = new DesktopReleaseCreateDTO();
        v200.setArch("x64");
        v200.setInstallerType("MSI");
        v200.setVersionCode(200);
        v200.setVersionName("2.0.0");
        v200.setForceUpdateFlag(0);
        v200.setMinSupportedVersionCode(100);
        v200.setDownloadUrl("https://intranet.company.local/releases/2.0.0.msi");
        v200.setFileSizeBytes(6_800_000L);
        v200.setPackageSha256(validSha);
        v200.setPlatformGlobalFlag(true);
        DesktopReleaseVO released200 = service.createRelease(v200);
        assertEquals(0L, released200.getTenantId());

        // 客户端 150 检查更新 -> 提示更新（非强制）
        DesktopReleaseCheckVO check150 = service.checkLatestRelease("x64", 150, null, null);
        assertTrue(check150.isHasUpdate());
        assertFalse(check150.isForceUpdate());
        assertEquals(200, check150.getLatest().getVersionCode());

        // 客户端 90 低于 minSupportedVersionCode=100 -> 自动升级为强制更新
        DesktopReleaseCheckVO check90 = service.checkLatestRelease("x64", 90, null, null);
        assertTrue(check90.isHasUpdate());
        assertTrue(check90.isForceUpdate());

        // 发布租户 200001 专属强制版本 2.2.0
        fileStore.registerTenantCode("xinyuan", 200001L);
        UserContext.setTenantId(200001L);
        DesktopReleaseCreateDTO v220 = new DesktopReleaseCreateDTO();
        v220.setArch("x64");
        v220.setInstallerType("NSIS");
        v220.setVersionCode(220);
        v220.setVersionName("2.2.0");
        v220.setForceUpdateFlag(1);
        v220.setMinSupportedVersionCode(200);
        v220.setDownloadUrl("https://oa.xinyuan.local/releases/2.2.0-setup.exe");
        v220.setFileSizeBytes(7_200_000L);
        v220.setPackageSha256("b".repeat(64));
        DesktopReleaseVO released220 = service.createRelease(v220);

        // 租户 xinyuan 客户端 200 命中租户专属 2.2.0 强制更新
        DesktopReleaseCheckVO tenantCheck = service.checkLatestRelease("x64", 200, "xinyuan", null);
        assertTrue(tenantCheck.isHasUpdate());
        assertTrue(tenantCheck.isForceUpdate());
        assertEquals(220, tenantCheck.getLatest().getVersionCode());

        // 乐观锁版本错误时拒绝变更状态
        DesktopReleaseStatusDTO staleStatus = new DesktopReleaseStatusDTO();
        staleStatus.setStatus("DISABLED");
        staleStatus.setVersion(99);
        assertThrows(ServiceException.class, () -> service.updateReleaseStatus(released220.getReleaseId(), staleStatus));

        // 管理员紧急停用/撤回 2.2.0 后，客户端立刻回落至平台全局 2.0.0（对 200 客户端无更新）
        DesktopReleaseStatusDTO disable220 = new DesktopReleaseStatusDTO();
        disable220.setStatus("DISABLED");
        disable220.setVersion(released220.getVersion());
        service.updateReleaseStatus(released220.getReleaseId(), disable220);

        DesktopReleaseCheckVO afterRollback = service.checkLatestRelease("x64", 200, "xinyuan", null);
        assertFalse(afterRollback.isHasUpdate());
        assertFalse(afterRollback.isForceUpdate());
        assertEquals(200, afterRollback.getLatest().getVersionCode());
    }

    private static final class InMemoryMultipartFile implements MultipartFile {
        private final String originalFileName;
        private final byte[] bytes;

        private InMemoryMultipartFile(String originalFileName, byte[] bytes) {
            this.originalFileName = originalFileName;
            this.bytes = bytes;
        }

        @Override
        public String getName() {
            return "file";
        }

        @Override
        public String getOriginalFilename() {
            return originalFileName;
        }

        @Override
        public String getContentType() {
            return "application/octet-stream";
        }

        @Override
        public boolean isEmpty() {
            return bytes.length == 0;
        }

        @Override
        public long getSize() {
            return bytes.length;
        }

        @Override
        public byte[] getBytes() {
            return bytes;
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(bytes);
        }

        @Override
        public void transferTo(File dest) throws IOException {
            Files.write(dest.toPath(), bytes);
        }
    }

    private static final class CapturedServletResponse {
        private final Map<String, String> headers = new HashMap<>();
        private final ByteArrayOutputStream output = new ByteArrayOutputStream();

        HttpServletResponse asHttpServletResponse() {
            ServletOutputStream servletOutput = new ServletOutputStream() {
                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setWriteListener(WriteListener writeListener) {
                    // no-op
                }

                @Override
                public void write(int b) {
                    output.write(b);
                }

                @Override
                public void write(byte[] b, int off, int len) {
                    output.write(b, off, len);
                }
            };
            return (HttpServletResponse) Proxy.newProxyInstance(
                    HttpServletResponse.class.getClassLoader(),
                    new Class<?>[] { HttpServletResponse.class },
                    (proxy, method, args) -> {
                        String name = method.getName();
                        if ("setHeader".equals(name) && args != null && args.length == 2) {
                            headers.put(String.valueOf(args[0]), String.valueOf(args[1]));
                            return null;
                        }
                        if ("getOutputStream".equals(name)) {
                            return servletOutput;
                        }
                        if ("getHeader".equals(name) && args != null && args.length == 1) {
                            return headers.get(String.valueOf(args[0]));
                        }
                        if (method.getReturnType() == boolean.class) {
                            return false;
                        }
                        if (method.getReturnType() == int.class) {
                            return 0;
                        }
                        return null;
                    });
        }

        String getHeader(String name) {
            return headers.get(name);
        }

        byte[] toByteArray() {
            return output.toByteArray();
        }
    }

    private static final class InMemoryDesktopReleaseMapper implements SysDesktopReleaseMapper {
        private final List<SysDesktopRelease> rows = new ArrayList<>();
        private long seq = 100L;

        @Override
        public SysDesktopRelease selectLatestPublished(Long tenantId, String osType, String arch) {
            return rows.stream()
                    .filter(r -> "PUBLISHED".equals(r.getStatus())
                            && Integer.valueOf(0).equals(r.getDeleted())
                            && Objects.equals(r.getOsType(), osType)
                            && Objects.equals(r.getArch(), arch)
                            && (Objects.equals(r.getTenantId(), tenantId) || Long.valueOf(0L).equals(r.getTenantId())))
                    .sorted(Comparator
                            .comparingInt((SysDesktopRelease r) -> Objects.equals(r.getTenantId(), tenantId) ? 0 : 1)
                            .thenComparing(SysDesktopRelease::getVersionCode, Comparator.reverseOrder())
                            .thenComparing(SysDesktopRelease::getReleaseId, Comparator.reverseOrder()))
                    .findFirst()
                    .orElse(null);
        }

        @Override
        public SysDesktopRelease selectPublishedById(Long releaseId) {
            for (SysDesktopRelease row : rows) {
                if (Objects.equals(row.getReleaseId(), releaseId)
                        && "PUBLISHED".equals(row.getStatus())
                        && Integer.valueOf(0).equals(row.getDeleted())) {
                    return row;
                }
            }
            return null;
        }

        @Override
        public SysFile selectInstallerFileById(Long fileId) {
            return null;
        }

        @Override
        public SysDesktopRelease selectByIdForTenant(Long releaseId, Long tenantId, boolean allowGlobal) {
            for (SysDesktopRelease row : rows) {
                boolean matchTenant = Objects.equals(row.getTenantId(), tenantId)
                        || (allowGlobal && Long.valueOf(0L).equals(row.getTenantId()));
                if (Objects.equals(row.getReleaseId(), releaseId)
                        && matchTenant
                        && Integer.valueOf(0).equals(row.getDeleted())) {
                    return row;
                }
            }
            return null;
        }

        @Override
        public Integer selectMaxPublishedVersionCode(Long tenantId, String osType, String arch) {
            return rows.stream()
                    .filter(r -> "PUBLISHED".equals(r.getStatus())
                            && Integer.valueOf(0).equals(r.getDeleted())
                            && Objects.equals(r.getTenantId(), tenantId)
                            && Objects.equals(r.getOsType(), osType)
                            && Objects.equals(r.getArch(), arch))
                    .map(SysDesktopRelease::getVersionCode)
                    .max(Integer::compareTo)
                    .orElse(null);
        }

        @Override
        public List<SysDesktopRelease> selectReleases(Long tenantId, boolean includeGlobal, String arch, String status) {
            List<SysDesktopRelease> result = new ArrayList<>();
            for (SysDesktopRelease row : rows) {
                boolean matchTenant = Objects.equals(row.getTenantId(), tenantId)
                        || (includeGlobal && Long.valueOf(0L).equals(row.getTenantId()));
                if (matchTenant
                        && Integer.valueOf(0).equals(row.getDeleted())
                        && (arch == null || Objects.equals(row.getArch(), arch))
                        && (status == null || Objects.equals(row.getStatus(), status))) {
                    result.add(row);
                }
            }
            return result;
        }

        @Override
        public int insertRelease(SysDesktopRelease release) {
            release.setReleaseId(++seq);
            rows.add(release);
            return 1;
        }

        @Override
        public int updateStatusWithOptimisticLock(
                Long releaseId,
                Long tenantId,
                String status,
                Integer expectedVersion,
                String updateBy,
                LocalDateTime updateTime) {
            for (SysDesktopRelease row : rows) {
                if (Objects.equals(row.getReleaseId(), releaseId)
                        && Objects.equals(row.getTenantId(), tenantId)
                        && Objects.equals(row.getVersion(), expectedVersion)) {
                    row.setStatus(status);
                    row.setVersion(expectedVersion + 1);
                    row.setUpdateBy(updateBy);
                    row.setUpdateTime(updateTime);
                    return 1;
                }
            }
            return 0;
        }
    }

    private static final class InMemoryInstallerFileStore implements DesktopInstallerFileStore {
        private final Path root;
        private final Map<Long, SysFile> files = new HashMap<>();
        private final Map<String, Long> tenantCodes = new HashMap<>();
        private long fileSeq = 1000L;

        private InMemoryInstallerFileStore(Path root) {
            this.root = root;
        }

        void registerTenantCode(String code, Long tenantId) {
            tenantCodes.put(code, tenantId);
        }

        @Override
        public String allocateRelativePath(String extension) {
            return "desktop-releases/test-" + (++fileSeq) + "." + extension;
        }

        @Override
        public Path resolvePhysicalPath(String relativePath) {
            return root.resolve(relativePath);
        }

        @Override
        public SysFile registerInstallerFile(
                Long tenantId,
                String operator,
                String relativePath,
                DesktopInstallerInspection inspection) {
            SysFile entity = new SysFile();
            entity.setFileId(++fileSeq);
            entity.setTenantId(tenantId);
            entity.setFileName(inspection.getOriginalFileName());
            entity.setFilePath(relativePath);
            entity.setFileHash(inspection.getPackageSha256());
            entity.setFileSize(inspection.getFileSizeBytes());
            entity.setFileType(inspection.getExtension());
            entity.setBizType(BIZ_TYPE_DESKTOP_INSTALLER);
            entity.setAccessType("PRIVATE");
            entity.setDeleted(0);
            files.put(entity.getFileId(), entity);
            return entity;
        }

        @Override
        public SysFile findInstallerFileById(Long fileId) {
            return files.get(fileId);
        }

        @Override
        public InputStream openInstallerStream(SysFile sysFile) throws IOException {
            return Files.newInputStream(root.resolve(sysFile.getFilePath()));
        }

        @Override
        public void deletePhysicalFileQuietly(String relativePath) {
            try {
                Files.deleteIfExists(root.resolve(relativePath));
            } catch (IOException ignored) {
                // ignore
            }
        }

        @Override
        public Long findActiveTenantIdByCode(String tenantCode) {
            return tenantCodes.get(tenantCode);
        }
    }
}
