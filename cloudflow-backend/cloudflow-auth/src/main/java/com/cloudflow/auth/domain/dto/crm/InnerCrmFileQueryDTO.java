package com.cloudflow.auth.domain.dto.crm;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 供 CRM 内部调用的文件元数据查询请求。
 */
@Data
public class InnerCrmFileQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String bizType;
    private String bizId;
    private List<Long> fileIds;
    private String accessType;
    private String createBy;
    private Long portalOwnerId;
    private Boolean requireNoPortalOwner;
    private Boolean requirePortalOwner;
}
