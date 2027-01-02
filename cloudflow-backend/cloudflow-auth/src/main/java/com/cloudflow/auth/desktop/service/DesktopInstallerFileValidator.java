package com.cloudflow.auth.desktop.service;

import com.cloudflow.common.core.exception.ServiceException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Windows 桌面端安装包安全校验器（流式落盘 + 魔数检验 + 自动 SHA-256，防大文件撑爆内存与伪造后缀）。
 */
@Component
public class DesktopInstallerFileValidator {

    /** 精确 200 MiB 单文件上传上限（PRD §4.3 / §5.1）。 */
    public static final long MAX_INSTALLER_SIZE_BYTES = 200L * 1024L * 1024L;
    private static final int STREAM_BUFFER_SIZE = 64 * 1024;

    public String resolveExtension(String originalFileName) {
        if (!StringUtils.hasText(originalFileName)) {
            throw new ServiceException("安装包文件名不能为空", 400);
        }
        String sanitizedName = Path.of(originalFileName).getFileName().toString().trim();
        int dotIndex = sanitizedName.lastIndexOf('.');
        if (dotIndex <= 0 || dotIndex >= sanitizedName.length() - 1) {
            throw new ServiceException("仅允许上传 .msi 或 .exe 格式的 Windows 安装包", 400);
        }
        String extension = sanitizedName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
        if (!"msi".equals(extension) && !"exe".equals(extension)) {
            throw new ServiceException("仅允许上传 .msi 或 .exe 格式的 Windows 安装包", 400);
        }
        return extension;
    }

    public String resolveInstallerType(String extension) {
        if ("msi".equalsIgnoreCase(extension)) {
            return "MSI";
        }
        if ("exe".equalsIgnoreCase(extension)) {
            return "NSIS";
        }
        throw new ServiceException("不支持的安装包扩展名: " + extension, 400);
    }

    /**
     * 流式校验并写入目标文件，同时计算精确字节大小与 SHA-256 摘要；任何校验失败立即删除目标临时文件。
     */
    public DesktopInstallerInspection streamValidateAndSave(
            InputStream inputStream,
            String originalFileName,
            long declaredSize,
            Path targetPath) {
        if (inputStream == null) {
            throw new ServiceException("安装包文件流不能为空", 400);
        }
        if (declaredSize > MAX_INSTALLER_SIZE_BYTES) {
            throw new ServiceException("单个桌面端安装包不能超过 200 MiB（209,715,200 字节）", 400);
        }

        String sanitizedFileName = sanitizeFileName(originalFileName);
        String extension = resolveExtension(sanitizedFileName);
        String installerType = resolveInstallerType(extension);

        MessageDigest sha256Digest = createSha256Digest();
        byte[] buffer = new byte[STREAM_BUFFER_SIZE];
        byte[] headerBytes = new byte[8];
        int headerRead = 0;
        long totalBytes = 0L;
        boolean succeeded = false;

        try {
            Path parentDir = targetPath.getParent();
            if (parentDir != null) {
                Files.createDirectories(parentDir);
            }
            try (OutputStream outputStream = Files.newOutputStream(targetPath)) {
                int readLength = inputStream.read(buffer);
                while (readLength != -1) {
                    totalBytes += readLength;
                    if (totalBytes > MAX_INSTALLER_SIZE_BYTES) {
                        throw new ServiceException("单个桌面端安装包不能超过 200 MiB（209,715,200 字节）", 400);
                    }
                    if (headerRead < headerBytes.length) {
                        int copyLen = Math.min(headerBytes.length - headerRead, readLength);
                        System.arraycopy(buffer, 0, headerBytes, headerRead, copyLen);
                        headerRead += copyLen;
                    }
                    sha256Digest.update(buffer, 0, readLength);
                    outputStream.write(buffer, 0, readLength);
                    readLength = inputStream.read(buffer);
                }
            }

            if (totalBytes == 0L || headerRead < 4) {
                throw new ServiceException("安装包文件内容为空或已损坏", 400);
            }
            assertMagicBytes(headerBytes, installerType);

            String sha256Hex = HexFormat.of().formatHex(sha256Digest.digest());
            succeeded = true;
            return new DesktopInstallerInspection(
                    sanitizedFileName,
                    extension,
                    installerType,
                    totalBytes,
                    sha256Hex,
                    targetPath);
        } catch (ServiceException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new ServiceException("保存桌面端安装包失败，请检查服务端磁盘空间与权限", 500);
        } finally {
            if (!succeeded) {
                deleteQuietly(targetPath);
            }
        }
    }

    public void assertMagicBytes(byte[] headerBytes, String installerType) {
        if ("MSI".equals(installerType)) {
            // OLE2 Compound Binary File: D0 CF 11 E0
            boolean validOle2 = headerBytes.length >= 4
                    && (headerBytes[0] & 0xFF) == 0xD0
                    && (headerBytes[1] & 0xFF) == 0xCF
                    && (headerBytes[2] & 0xFF) == 0x11
                    && (headerBytes[3] & 0xFF) == 0xE0;
            if (!validOle2) {
                throw new ServiceException("文件头校验失败：不是有效的 Windows MSI 安装包", 400);
            }
            return;
        }
        if ("NSIS".equals(installerType)) {
            // Windows PE Executable: 4D 5A ('MZ')
            boolean validPe = headerBytes.length >= 2
                    && (headerBytes[0] & 0xFF) == 0x4D
                    && (headerBytes[1] & 0xFF) == 0x5A;
            if (!validPe) {
                throw new ServiceException("文件头校验失败：不是有效的 Windows EXE 安装包", 400);
            }
            return;
        }
        throw new ServiceException("不支持的安装包类型: " + installerType, 400);
    }

    private String sanitizeFileName(String originalFileName) {
        String baseName = Path.of(originalFileName).getFileName().toString().trim();
        String cleaned = baseName.replaceAll("[\\r\\n\\t\\\\/:*?\"<>|]", "_");
        return cleaned.length() > 120 ? cleaned.substring(cleaned.length() - 120) : cleaned;
    }

    private MessageDigest createSha256Digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new ServiceException("运行环境不支持 SHA-256 摘要算法", 500);
        }
    }

    private void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // 忽略临时文件清理异常
        }
    }
}
