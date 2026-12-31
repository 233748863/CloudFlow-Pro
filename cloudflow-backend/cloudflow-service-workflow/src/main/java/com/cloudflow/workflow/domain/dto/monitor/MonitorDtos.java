package com.cloudflow.workflow.domain.dto.monitor;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

public final class MonitorDtos {

    private MonitorDtos() {
    }

    @Data
    public static class InstanceQuery implements Serializable {
        private static final long serialVersionUID = 1L;
        private String businessModule;
        private String processKey;
        private String status;
        private Long startUserId;
        private Boolean timeoutOnly;
        private String keyword;
        private String startDateFrom;
        private String startDateTo;
        private Integer pageNum = 1;
        private Integer pageSize = 20;
    }

    @Data
    public static class InterveneReq implements Serializable {
        private static final long serialVersionUID = 1L;
        /** PAUSE / RESUME / TERMINATE / REASSIGN / COMPLETE_TIMER / RETRY_NODE */
        private String action;
        private String taskId;
        private String nodeKey;
        private Long targetUserId;
        private String reason;
    }

    @Data
    public static class AlertQuery implements Serializable {
        private static final long serialVersionUID = 1L;
        /** SLA_TIMEOUT / ENGINE_ANOMALY / BIZ_RECONCILE */
        private String alertCategory;
        private String severity;
        private Integer resolvedFlag;
        private String keyword;
        private Long tenantId;
        private Integer pageNum = 1;
        private Integer pageSize = 20;
    }

    @Data
    public static class AlertHandleReq implements Serializable {
        private static final long serialVersionUID = 1L;
        /** URGE / ESCALATE / REASSIGN / RETRY / MANUAL_CLOSE */
        private String action;
        private Long targetUserId;
        private String note;
    }

    @Data
    public static class DlqQuery implements Serializable {
        private static final long serialVersionUID = 1L;
        private String sourceType;
        private String status;
        private String keyword;
        private Long tenantId;
        private Integer pageNum = 1;
        private Integer pageSize = 20;
    }

    @Data
    public static class DlqBatchReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private List<Long> ids;
        private String note;
    }

    @Data
    public static class SlaRuleSaveReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private List<SlaRuleItemReq> rules;
    }

    @Data
    public static class SlaRuleItemReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long id;
        private String businessModule;
        private Integer levelNo;
        private Integer timeoutMinutes;
        private String actionType;
        private String actionTarget;
        private Boolean enabled = Boolean.TRUE;
    }

    @Data
    public static class AuditLogQuery implements Serializable {
        private static final long serialVersionUID = 1L;
        private String targetType;
        private String targetId;
        private String operationType;
        private String keyword;
        private Integer pageNum = 1;
        private Integer pageSize = 20;
    }
}
