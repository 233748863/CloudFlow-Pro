package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_audit_log")
public class WfAuditLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String auditId;
    private Long tenantId;
    private String operationType;
    private String targetType;
    private String targetId;
    private String targetName;
    private String operatorId;
    private String operatorName;
    private String operationReason;
    private String operationDetailsJson;
    private String operationResult;
    private String errorMessage;
    private String ipAddress;
    private LocalDateTime createTime;
}
