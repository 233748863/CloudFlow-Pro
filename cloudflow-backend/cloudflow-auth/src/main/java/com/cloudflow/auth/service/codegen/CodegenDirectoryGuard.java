package com.cloudflow.auth.service.codegen;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 纯 JDK NIO 安全写盘守卫：防路径穿越、防符号链接劫持、原子替换写盘（零 JNA 本地库依赖）。
 */
public final class CodegenDirectoryGuard implements AutoCloseable {

    private final Path canonicalRoot;

    public CodegenDirectoryGuard(Path projectRoot) throws IOException {
        if (projectRoot == null) {
            throw new IOException("项目根目录不能为空");
        }
        Path normalized = projectRoot.toAbsolutePath().normalize();
        verifyNoSymlinkChain(normalized);
        if (!Files.isDirectory(normalized, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("写盘根目录不存在或非普通目录: " + normalized);
        }
        this.canonicalRoot = normalized.toRealPath();
    }

    public void createDirectories(Path projectRoot, Path directory) throws IOException {
        Path normalizedDir = directory.toAbsolutePath().normalize();
        if (!normalizedDir.startsWith(canonicalRoot)) {
            throw new IOException("写盘目录越过项目边界: " + directory);
        }
        Path cursor = canonicalRoot;
        for (Path segment : canonicalRoot.relativize(normalizedDir)) {
            if (segment.toString().isEmpty()) {
                continue;
            }
            cursor = cursor.resolve(segment);
            if (Files.isSymbolicLink(cursor)) {
                throw new IOException("写盘目录禁止穿越符号链接: " + cursor);
            }
            if (!Files.exists(cursor, LinkOption.NOFOLLOW_LINKS)) {
                Files.createDirectory(cursor);
            } else if (!Files.isDirectory(cursor, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("写盘目录在检查后被替换: " + cursor);
            }
            if (!cursor.toRealPath().startsWith(canonicalRoot)) {
                throw new IOException("写盘目录真实路径越界: " + cursor);
            }
        }
    }

    public Path filePath(Path target) throws IOException {
        Path normalized = target.toAbsolutePath().normalize();
        Path parent = normalized.getParent();
        if (parent == null || !normalized.startsWith(canonicalRoot)) {
            throw new IOException("写盘目标越过项目边界: " + target);
        }
        if (!Files.isDirectory(parent, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(parent)) {
            throw new IOException("写盘父目录无效或为符号链接: " + parent);
        }
        if (!parent.toRealPath().startsWith(canonicalRoot)) {
            throw new IOException("写盘父目录真实路径越界: " + parent);
        }
        return normalized;
    }

    public void writeFile(Path target, String source, boolean overwrite) throws IOException {
        Path fixedTarget = filePath(target);
        if (Files.isSymbolicLink(fixedTarget)) {
            throw new IOException("禁止写入符号链接目标: " + fixedTarget);
        }
        if (!overwrite) {
            writeNewFile(fixedTarget, source);
            return;
        }
        if (!Files.isRegularFile(fixedTarget, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("禁止覆盖符号链接或非普通文件");
        }
        Path temporary = fixedTarget.resolveSibling(".codegen-" + UUID.randomUUID() + ".tmp");
        try {
            writeNewFile(temporary, source);
            try {
                Files.move(temporary, fixedTarget, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException atomicUnsupported) {
                Files.move(temporary, fixedTarget, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private void verifyNoSymlinkChain(Path directory) throws IOException {
        Path cursor = directory.getRoot();
        if (cursor == null) {
            throw new IOException("无法解析写盘根目录: " + directory);
        }
        for (Path segment : directory) {
            cursor = cursor.resolve(segment);
            if (Files.isSymbolicLink(cursor)) {
                throw new IOException("写盘目录包含符号链接: " + cursor);
            }
        }
    }

    private void writeNewFile(Path target, String source) throws IOException {
        Set<OpenOption> options = new HashSet<>();
        options.add(StandardOpenOption.WRITE);
        options.add(StandardOpenOption.CREATE_NEW);
        options.add(LinkOption.NOFOLLOW_LINKS);
        try (SeekableByteChannel channel = Files.newByteChannel(target, options)) {
            ByteBuffer content = StandardCharsets.UTF_8.encode(source);
            while (content.hasRemaining()) {
                channel.write(content);
            }
        }
    }

    @Override
    public void close() {
        // 纯 JDK NIO 守卫无原生句柄需释放
    }
}
