package com.cloudflow.auth.desktop.service;

import com.cloudflow.auth.desktop.dto.DesktopReleaseCreateDTO;
import com.cloudflow.auth.desktop.dto.DesktopReleaseStatusDTO;
import com.cloudflow.auth.desktop.entity.SysDesktopRelease;
import com.cloudflow.auth.desktop.mapper.SysDesktopReleaseMapper;
import com.cloudflow.auth.desktop.vo.DesktopInstallerUploadVO;
import com.cloudflow.auth.desktop.vo.DesktopReleaseCheckVO;
import com.cloudflow.auth.desktop.vo.DesktopReleaseVO;
import com.cloudflow.auth.domain.SysFile;
import com.cloudflow.auth.platform.PlatformAccessProperties;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 私有化 Windows 桌面客户端版本发布、更新检测与安全流式下载服务（V2-DESK-03 / V2-DESK-04）。
 */
@Service
@RequiredArgsConstructor
public class DesktopReleaseService {

    private static final String OS_WINDOWS = "WINDOWS";
    private static final List<String> VALID_ARCHS = List.of("x64");
    private static final List<String> VALID_INSTALLER_TYPES = List.of("MSI", "NSIS");
    private static final List<String> VALID_STATUSES = List.of("DRAFT", "PUBLISHED", "DISABLED");
    private static final int DOWNLOAD_BUFFER_SIZE = 64 * 1024;
    private static final Long PLATFORM_GLOBAL_TENANT_ID = 0L;

    private final SysDesktopReleaseMapper desktopReleaseMapper;
    private final DesktopInstallerFileValidator installerFileValidator;
    private final DesktopInstallerFileStore installerFileStore;

    @Autowired(required = false)
    private PlatformAccessProperties platformAccessProperties;

    /**
     * 匿名受限更新检查接口：支持按 tenantCode 映射租户，租户专属版本优先于平台全局版本（tenant_id = 0）。
     */
    public DesktopReleaseCheckVO checkLatestRelease(
            String arch,
            Integer currentVersionCode,
            String tenantCode,
            Long contextTenantId) {
        String normalizedArch = normalizeArch(arch);
        int clientCode = currentVersionCode == null || currentVersionCode < 0 ? 0 : currentVersionCode;

        Long effectiveTenantId = PLATFORM_GLOBAL_TENANT_ID;
        if (StringUtils.hasText(tenantCode)) {
            Long matchedTenantId = installerFileStore.findActiveTenantIdByCode(tenantCode);
            if (matchedTenantId != null) {
                effectiveTenantId = matchedTenantId;
            }
        } else if (contextTenantId != null && contextTenantId > 0L) {
            effectiveTenantId = contextTenantId;
        }

        SysDesktopRelease latest = desktopReleaseMapper.selectLatestPublished(
                effectiveTenantId, OS_WINDOWS, normalizedArch);

        DesktopReleaseCheckVO result = new DesktopReleaseCheckVO();
        result.setCurrentVersionCode(clientCode);

        if (latest == null) {
            result.setHasUpdate(false);
            result.setForceUpdate(false);
            result.setLatest(null);
            return result;
        }

        boolean hasUpdate = latest.getVersionCode() != null && latest.getVersionCode() > clientCode;
        int minSupported = latest.getMinSupportedVersionCode() == null ? 1 : latest.getMinSupportedVersionCode();
        boolean forceUpdate = hasUpdate
                && (Integer.valueOf(1).equals(latest.getForceUpdateFlag()) || clientCode < minSupported);

        result.setHasUpdate(hasUpdate);
        result.setForceUpdate(forceUpdate);
        result.setLatest(toVO(latest));
        return result;
    }

    /**
     * 公开受限安装包流式下载：严格按 PUBLISHED 状态的 releaseId 反查绑定安装包，绝不接受任意 fileId。
     */
    public void streamReleaseDownload(Long releaseId, HttpServletResponse response) {
        if (releaseId == null || releaseId <= 0L) {
            throw new ServiceException("无效的发布版本标识", 400);
        }
        SysDesktopRelease release = desktopReleaseMapper.selectPublishedById(releaseId);
        if (release == null || release.getDownloadFileId() == null) {
            throw new ServiceException("目标客户端版本不存在、已下架或未托管本地安装包", 404);
        }
        SysFile installerFile = installerFileStore.findInstallerFileById(release.getDownloadFileId());
        if (installerFile == null
                || !DesktopInstallerFileStore.BIZ_TYPE_DESKTOP_INSTALLER.equals(installerFile.getBizType())) {
            throw new ServiceException("关联的客户端安装包不可用", 404);
        }

        String downloadFileName = StringUtils.hasText(installerFile.getFileName())
                ? installerFile.getFileName()
                : "CloudFlowPro-" + release.getVersionName() + ("MSI".equalsIgnoreCase(release.getInstallerType()) ? ".msi" : ".exe");

        response.setContentType("application/octet-stream");
        response.setHeader("Cache-Control", "public, max-age=300");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");
        if (StringUtils.hasText(release.getPackageSha256())) {
            response.setHeader("X-Package-Sha256", release.getPackageSha256());
        }
        if (installerFile.getFileSize() != null && installerFile.getFileSize() > 0L) {
            response.setContentLengthLong(installerFile.getFileSize());
        }
        response.setHeader(
                "Content-Disposition",
                ContentDisposition.attachment().filename(downloadFileName, StandardCharsets.UTF_8).build().toString());

        try (InputStream inputStream = installerFileStore.openInstallerStream(installerFile)) {
            OutputStream outputStream = response.getOutputStream();
            byte[] buffer = new byte[DOWNLOAD_BUFFER_SIZE];
            int read = inputStream.read(buffer);
            while (read != -1) {
                outputStream.write(buffer, 0, read);
                read = inputStream.read(buffer);
            }
            outputStream.flush();
        } catch (ServiceException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new ServiceException("安装包下载流传输失败，请重试", 503);
        }
    }

    /**
     * 管理员上传 Windows 安装包（.msi / .exe，上限 200 MiB，自动验证魔数并计算 SHA-256）。
     */
    @Transactional(rollbackFor = Exception.class)
    public DesktopInstallerUploadVO uploadInstaller(MultipartFile file) {
        Long tenantId = requireTenantId();
        String operator = currentOperator();
        if (file == null || file.isEmpty()) {
            throw new ServiceException("请选择要上传的 .msi 或 .exe 安装包", 400);
        }

        String extension = installerFileValidator.resolveExtension(file.getOriginalFilename());
        String relativePath = installerFileStore.allocateRelativePath(extension);
        Path physicalPath = installerFileStore.resolvePhysicalPath(relativePath);

        DesktopInstallerInspection inspection;
        try (InputStream inputStream = file.getInputStream()) {
            inspection = installerFileValidator.streamValidateAndSave(
                    inputStream,
                    file.getOriginalFilename(),
                    file.getSize(),
                    physicalPath);
        } catch (ServiceException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new ServiceException("读取上传安装包流失败", 400);
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        installerFileStore.deletePhysicalFileQuietly(relativePath);
                    }
                }
            });
        }

        SysFile storedFile = installerFileStore.registerInstallerFile(tenantId, operator, relativePath, inspection);

        DesktopInstallerUploadVO vo = new DesktopInstallerUploadVO();
        vo.setFileId(storedFile.getFileId());
        vo.setFileName(inspection.getOriginalFileName());
        vo.setInstallerType(inspection.getInstallerType());
        vo.setFileSizeBytes(inspection.getFileSizeBytes());
        vo.setPackageSha256(inspection.getPackageSha256());
        return vo;
    }

    public List<DesktopReleaseVO> listReleases(String arch, String status) {
        Long tenantId = requireTenantId();
        String normalizedArch = StringUtils.hasText(arch) ? normalizeArch(arch) : null;
        String normalizedStatus = StringUtils.hasText(status) ? normalizeStatus(status) : null;
        List<SysDesktopRelease> rows = desktopReleaseMapper.selectReleases(
                tenantId, true, normalizedArch, normalizedStatus);
        List<DesktopReleaseVO> result = new ArrayList<>(rows.size());
        for (SysDesktopRelease row : rows) {
            result.add(toVO(row));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "发布Windows桌面客户端版本", highRisk = true)
    public DesktopReleaseVO createRelease(DesktopReleaseCreateDTO dto) {
        Long currentTenantId = requireTenantId();
        String operator = currentOperator();
        String normalizedArch = normalizeArch(dto.getArch());
        String installerType = normalizeInstallerType(dto.getInstallerType());
        String status = StringUtils.hasText(dto.getStatus()) ? normalizeStatus(dto.getStatus()) : "PUBLISHED";

        Long targetTenantId = Boolean.TRUE.equals(dto.getPlatformGlobalFlag()) && isSuperTenantOperator(currentTenantId)
                ? PLATFORM_GLOBAL_TENANT_ID
                : currentTenantId;

        if ("PUBLISHED".equals(status)) {
            Integer maxCode = desktopReleaseMapper.selectMaxPublishedVersionCode(
                    targetTenantId, OS_WINDOWS, normalizedArch);
            if (maxCode != null && dto.getVersionCode() <= maxCode) {
                throw new ServiceException(
                        "发布版本的整数版本号必须严格大于当前最新已发布版本号（当前最大为 " + maxCode + "）", 400);
            }
        }

        Long fileSizeBytes;
        String packageSha256;
        Long downloadFileId = dto.getDownloadFileId();
        String downloadUrl = safeTrim(dto.getDownloadUrl());

        if (downloadFileId != null) {
            SysFile installerFile = installerFileStore.findInstallerFileById(downloadFileId);
            if (installerFile == null
                    || !DesktopInstallerFileStore.BIZ_TYPE_DESKTOP_INSTALLER.equals(installerFile.getBizType())) {
                throw new ServiceException("关联的桌面安装包不存在，请先上传安装包", 400);
            }
            if (!Objects.equals(installerFile.getTenantId(), currentTenantId)) {
                throw new ServiceException("无权引用其他租户的安装包文件", 403);
            }
            fileSizeBytes = installerFile.getFileSize() == null ? 0L : installerFile.getFileSize();
            packageSha256 = normalizeSha256(installerFile.getFileHash());
            String expectedType = installerFileValidator.resolveInstallerType(installerFile.getFileType());
            if (!expectedType.equals(installerType)) {
                throw new ServiceException("安装包类型与上传文件格式不一致（应为 " + expectedType + "）", 400);
            }
        } else {
            if (!isAllowedHttpUrl(downloadUrl)) {
                throw new ServiceException("未上传安装包文件时，必须填写合法的 http:// 或 https:// 镜像下载地址", 400);
            }
            packageSha256 = normalizeSha256(dto.getPackageSha256());
            fileSizeBytes = dto.getFileSizeBytes() != null && dto.getFileSizeBytes() > 0L ? dto.getFileSizeBytes() : 0L;
        }

        int minSupported = dto.getMinSupportedVersionCode() == null ? 1 : dto.getMinSupportedVersionCode();
        if (minSupported > dto.getVersionCode()) {
            throw new ServiceException("最低兼容版本号不能大于当前发布版本号", 400);
        }

        LocalDateTime now = LocalDateTime.now();
        SysDesktopRelease entity = new SysDesktopRelease();
        entity.setTenantId(targetTenantId);
        entity.setOsType(OS_WINDOWS);
        entity.setArch(normalizedArch);
        entity.setInstallerType(installerType);
        entity.setVersionCode(dto.getVersionCode());
        entity.setVersionName(dto.getVersionName().trim());
        entity.setForceUpdateFlag(Integer.valueOf(1).equals(dto.getForceUpdateFlag()) ? 1 : 0);
        entity.setMinSupportedVersionCode(minSupported);
        entity.setDownloadFileId(downloadFileId);
        entity.setDownloadUrl(downloadUrl);
        entity.setFileSizeBytes(fileSizeBytes);
        entity.setPackageSha256(packageSha256);
        entity.setUpdaterSignature(StringUtils.hasText(dto.getUpdaterSignature()) ? dto.getUpdaterSignature().trim() : null);
        entity.setReleaseNotes(safeTrim(dto.getReleaseNotes()));
        entity.setStatus(status);
        entity.setDeleted(0);
        entity.setVersion(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);

        desktopReleaseMapper.insertRelease(entity);
        return toVO(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "变更Windows桌面客户端版本状态", highRisk = true)
    public DesktopReleaseVO updateReleaseStatus(Long releaseId, DesktopReleaseStatusDTO dto) {
        Long currentTenantId = requireTenantId();
        boolean allowGlobal = isSuperTenantOperator(currentTenantId);
        String targetStatus = normalizeStatus(dto.getStatus());

        SysDesktopRelease existing = desktopReleaseMapper.selectByIdForTenant(releaseId, currentTenantId, allowGlobal);
        if (existing == null) {
            throw new ServiceException("目标桌面客户端发布记录不存在或无权操作", 404);
        }

        LocalDateTime now = LocalDateTime.now();
        int updated = desktopReleaseMapper.updateStatusWithOptimisticLock(
                existing.getReleaseId(),
                existing.getTenantId(),
                targetStatus,
                dto.getVersion(),
                currentOperator(),
                now);
        if (updated != 1) {
            throw new ServiceException("版本记录已被其他管理员修改，请刷新后重试", 409);
        }

        existing.setStatus(targetStatus);
        existing.setVersion(dto.getVersion() + 1);
        existing.setUpdateBy(currentOperator());
        existing.setUpdateTime(now);
        return toVO(existing);
    }

    private String normalizeArch(String arch) {
        if (!StringUtils.hasText(arch)) {
            return "x64";
        }
        String lower = arch.trim().toLowerCase(Locale.ROOT);
        if (!VALID_ARCHS.contains(lower)) {
            throw new ServiceException("本期仅支持 Windows x64 架构客户端", 400);
        }
        return lower;
    }

    private String normalizeInstallerType(String installerType) {
        if (!StringUtils.hasText(installerType)) {
            throw new ServiceException("安装包类型不能为空", 400);
        }
        String upper = installerType.trim().toUpperCase(Locale.ROOT);
        if (!VALID_INSTALLER_TYPES.contains(upper)) {
            throw new ServiceException("安装包类型仅支持 MSI 或 NSIS", 400);
        }
        return upper;
    }

    private String normalizeStatus(String status) {
        if (!StringUtils.hasText(status)) {
            throw new ServiceException("版本状态不能为空", 400);
        }
        String upper = status.trim().toUpperCase(Locale.ROOT);
        if (!VALID_STATUSES.contains(upper)) {
            throw new ServiceException("版本状态仅支持 DRAFT / PUBLISHED / DISABLED", 400);
        }
        return upper;
    }

    private String normalizeSha256(String rawHash) {
        if (!StringUtils.hasText(rawHash)) {
            throw new ServiceException("缺少 64 位 SHA-256 校验摘要，无法发布", 400);
        }
        String clean = rawHash.trim().toLowerCase(Locale.ROOT);
        if (!clean.matches("[0-9a-f]{64}")) {
            throw new ServiceException("SHA-256 摘要必须为 64 位十六进制字符", 400);
        }
        return clean;
    }

    private boolean isAllowedHttpUrl(String url) {
        if (!StringUtils.hasText(url)) {
            return false;
        }
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    private boolean isSuperTenantOperator(Long tenantId) {
        if (tenantId == null) {
            return false;
        }
        if (platformAccessProperties != null && platformAccessProperties.configured()
                && tenantId.equals(platformAccessProperties.getManagementTenantId())) {
            return true;
        }
        return Long.valueOf(100000L).equals(tenantId)
                || Long.valueOf(1L).equals(tenantId)
                || PLATFORM_GLOBAL_TENANT_ID.equals(tenantId);
    }

    private Long requireTenantId() {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null) {
            throw new ServiceException("缺少租户上下文", 401);
        }
        return tenantId;
    }

    private String currentOperator() {
        String userName = UserContext.getUserName();
        return StringUtils.hasText(userName) ? userName : "system";
    }

    private String safeTrim(String text) {
        return text == null ? "" : text.trim();
    }

    private DesktopReleaseVO toVO(SysDesktopRelease entity) {
        DesktopReleaseVO vo = new DesktopReleaseVO();
        vo.setReleaseId(entity.getReleaseId());
        vo.setTenantId(entity.getTenantId());
        vo.setOsType(entity.getOsType());
        vo.setArch(entity.getArch());
        vo.setInstallerType(entity.getInstallerType());
        vo.setVersionCode(entity.getVersionCode());
        vo.setVersionName(entity.getVersionName());
        vo.setForceUpdate(Integer.valueOf(1).equals(entity.getForceUpdateFlag()));
        vo.setMinSupportedVersionCode(entity.getMinSupportedVersionCode());
        vo.setDownloadFileId(entity.getDownloadFileId());
        vo.setDownloadUrl(entity.getDownloadUrl());
        if (entity.getDownloadFileId() != null && entity.getReleaseId() != null) {
            vo.setResolvedDownloadPath("/auth/desktop/release/" + entity.getReleaseId() + "/download");
        } else {
            vo.setResolvedDownloadPath(entity.getDownloadUrl());
        }
        vo.setFileSizeBytes(entity.getFileSizeBytes());
        vo.setPackageSha256(entity.getPackageSha256());
        vo.setUpdaterSignature(entity.getUpdaterSignature());
        vo.setReleaseNotes(entity.getReleaseNotes());
        vo.setStatus(entity.getStatus());
        vo.setVersion(entity.getVersion());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }
}
