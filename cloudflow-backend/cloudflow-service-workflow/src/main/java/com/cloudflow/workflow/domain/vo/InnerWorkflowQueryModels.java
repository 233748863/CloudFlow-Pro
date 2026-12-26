package com.cloudflow.workflow.domain.vo;

import java.time.LocalDateTime;
import lombok.Data;

public final class InnerWorkflowQueryModels {

    private InnerWorkflowQueryModels() {
    }

    @Data
    public static class DefinitionVO {
        private String definitionId;
        private String modelJson;
        private Integer version;
        private Integer lockVersion;
    }

    @Data
    public static class InstanceVO {
        private String instanceId;
        private String definitionId;
        private String processDefKey;
        private String businessKey;
        private String status;
        private Long startUserId;
        private String variables;
        private LocalDateTime createTime;
        private LocalDateTime updateTime;
        private LocalDateTime endTime;
    }

    @Data
    public static class InstanceCheckReq {
        private Long tenantId;
        private String instanceId;
        private Long startUserId;
        private String definitionId;
        private String processDefKey;
        private String businessKey;
        private String businessType;
        private String businessId;
        private Long settlementId;
        private Integer settlementRevision;
        private boolean forUpdate;
    }

    @Data
    public static class DecisionCheckReq {
        private Long tenantId;
        private String instanceId;
        private String status;
        private Long actor;
        private Long excludedActor;
        private String businessKey;
        private String businessType;
        private String businessId;
        private String nodeId;
        /** HR_ADVANCE / HR_OFFER / HR_SETTLEMENT / OA_SETTLEMENT_PAYMENT */
        private String mode;
    }

    @Data
    public static class TaskBusinessReq {
        private Long tenantId;
        private String taskId;
        private Long userId;
        private String businessType;
        private boolean requireTodo;
        private String mode;
    }

    @Data
    public static class TaskBusinessVO {
        private String instanceId;
        private String taskId;
        private String nodeKey;
        private String status;
        private String instanceStatus;
        private String businessType;
        private String businessId;
    }
}
