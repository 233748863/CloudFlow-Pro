package com.cloudflow.workflow.domain.dto.approval;

import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 沉浸式审批抽屉办理动作统一入参
 */
@Data
public class ApprovalTaskActionDTO {

    private String comment;
    private String targetNodeKey;
    private String rejectStrategy;
    private Long targetUserId;
    private List<Long> signUserIds;
    /** 动态业务表单修改值（由后端按当前节点字段权限严格白名单校验） */
    private Map<String, Object> formData;
}
