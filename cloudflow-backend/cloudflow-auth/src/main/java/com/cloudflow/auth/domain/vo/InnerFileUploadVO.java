package com.cloudflow.auth.domain.vo;

/**
 * 内部文件上传标准返回视图。
 */
public record InnerFileUploadVO(
        String fileId,
        String fileName,
        Long size,
        String extension) {
}
