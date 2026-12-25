package com.cloudflow.auth.domain.dto.crm;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.io.Serializable;
import lombok.Data;

/**
 * 供 CRM 内部调用的私有文件元数据登记请求。
 */
@Data
public class InnerCrmPrivateFileCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "fileName不能为空")
    private String fileName;

    @NotBlank(message = "storagePath不能为空")
    private String storagePath;

    private String url;

    private String storageType;

    private String storageBucket;

    private String objectKey;

    @NotNull(message = "fileSize不能为空")
    @Positive(message = "fileSize必须大于0")
    private Long fileSize;

    private String fileType;

    private String fileHash;

    @NotBlank(message = "bizType不能为空")
    private String bizType;

    @NotBlank(message = "bizId不能为空")
    private String bizId;

    private String uploaderId;

    private String remark;
}
