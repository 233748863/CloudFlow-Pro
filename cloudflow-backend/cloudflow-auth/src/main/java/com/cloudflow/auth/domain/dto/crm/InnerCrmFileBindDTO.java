package com.cloudflow.auth.domain.dto.crm;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 供 CRM 内部调用的文件安全绑定请求。
 */
@Data
public class InnerCrmFileBindDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "bizType不能为空")
    private String bizType;

    @NotBlank(message = "bizId不能为空")
    private String bizId;

    @NotEmpty(message = "fileIds不能为空")
    private List<Long> fileIds;

    private String operatorName;

    /**
     * 可选：限定原业务类型（如 PORTAL_TICKET_UPLOAD），不传则仅允许绑定未绑定或同业务文件。
     */
    private String expectedBizType;

    /**
     * 可选：限定门户上传者ID。
     */
    private Long portalOwnerId;

    /**
     * 可选：限定访问类型（如 PRIVATE）。
     */
    private String accessType;
}
