package com.cloudflow.auth.desktop.service;

import com.cloudflow.auth.desktop.mapper.SysDesktopReleaseMapper;
import com.cloudflow.auth.domain.SysFile;
import com.cloudflow.auth.domain.SysTenant;
import com.cloudflow.auth.enums.FileStorageType;
import com.cloudflow.auth.mapper.SysFileMapper;
import com.cloudflow.auth.mapper.SysTenantMapper;
import com.cloudflow.auth.storage.FileStorageRules;
import com.cloudflow.common.core.exception.ServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 基于本地受控存储与 sys_file 表的桌面端安装包存储实现。
 */
@Component
@RequiredArgsConstructor
public class LocalDesktopInstallerFileStore implements DesktopInstallerFileStore {

    private static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM");

    private final SysFileMapper sysFileMapper;
    private final SysDesktopReleaseMapper desktopReleaseMapper;
    private final SysTenantMapper sysTenantMapper;

    @Override
    public String allocateRelativePath(String extension) {
        String monthSegment = LocalDate.now().format(MONTH_FORMATTER);
        String uniqueId = UUID.randomUUID().toString().replace("-", "");
        return "desktop-releases/" + monthSegment + "/" + uniqueId + "." + extension;
    }

    @Override
    public Path resolvePhysicalPath(String relativePath) {
        return FileStorageRules.localFile(relativePath);
    }

    @Override
    public SysFile registerInstallerFile(
            Long tenantId,
            String operator,
            String relativePath,
            DesktopInstallerInspection inspection) {
        SysFile entity = new SysFile();
        entity.setTenantId(tenantId);
        entity.setFileName(inspection.getOriginalFileName());
        entity.setFilePath(relativePath);
        entity.setUrl("");
        entity.setStorageType(FileStorageType.LOCAL.name());
        entity.setFileHash(inspection.getPackageSha256());
        entity.setAccessType("PRIVATE");
        entity.setBizType(BIZ_TYPE_DESKTOP_INSTALLER);
        entity.setBizId(inspection.getInstallerType());
        entity.setRefCount(1);
        entity.setFileSize(inspection.getFileSizeBytes());
        entity.setFileType(inspection.getExtension());
        entity.setCreateBy(operator);
        entity.setCreateTime(LocalDateTime.now());
        entity.setDeleted(0);
        entity.setRemark("Windows桌面客户端私有化发布安装包");

        int inserted = sysFileMapper.insert(entity);
        if (inserted != 1 || entity.getFileId() == null) {
            throw new ServiceException("保存桌面安装包文件记录失败", 500);
        }
        return entity;
    }

    @Override
    public SysFile findInstallerFileById(Long fileId) {
        if (fileId == null) {
            return null;
        }
        return desktopReleaseMapper.selectInstallerFileById(fileId);
    }

    @Override
    public InputStream openInstallerStream(SysFile sysFile) throws IOException {
        Path physicalPath = FileStorageRules.localFile(sysFile.getFilePath());
        if (!Files.isRegularFile(physicalPath)) {
            throw new ServiceException("安装包物理文件不存在或已被移除", 404);
        }
        return Files.newInputStream(physicalPath);
    }

    @Override
    public void deletePhysicalFileQuietly(String relativePath) {
        if (!StringUtils.hasText(relativePath)) {
            return;
        }
        try {
            Path physicalPath = FileStorageRules.localFile(relativePath);
            Files.deleteIfExists(physicalPath);
        } catch (RuntimeException | IOException ignored) {
            // 忽略回滚清理异常
        }
    }

    @Override
    public Long findActiveTenantIdByCode(String tenantCode) {
        if (!StringUtils.hasText(tenantCode)) {
            return null;
        }
        SysTenant tenant = sysTenantMapper.selectActiveByTenantCode(tenantCode.trim());
        return tenant == null ? null : tenant.getTenantId();
    }
}
