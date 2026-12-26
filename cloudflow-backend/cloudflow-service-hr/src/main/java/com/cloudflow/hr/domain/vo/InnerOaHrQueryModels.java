package com.cloudflow.hr.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

public final class InnerOaHrQueryModels {

    private InnerOaHrQueryModels() {
    }

    @Data
    public static class EmployeeRefVO {
        private Long id;
        private Long tenantId;
        private String employeeNo;
        private String name;
        private Long userId;
        private Long deptId;
        private Long jobLevelId;
        private String employeeStatus;
    }

    @Data
    public static class JobLevelRefVO {
        private Long id;
        private Long tenantId;
        private String name;
    }

    @Data
    public static class AdvancePaymentSourceVO {
        private Long advanceId;
        private Long employeeId;
        private Long userId;
        private String employeeName;
        private Long deptId;
        private String advanceNo;
        private BigDecimal amount;
        private String purpose;
        private String status;
        private String approvalStatus;
        private String instanceId;
        private Long paymentRequestId;
    }

    @Data
    public static class SettlementPaymentSourceVO {
        private Long settlementId;
        private Long employeeId;
        private Long userId;
        private String employeeName;
        private Long deptId;
        private String settlementNo;
        private BigDecimal amount;
        private String status;
        private String approvalStatus;
        private String instanceId;
        private Long paymentRequestId;
        private Long submitterUserId;
        private Integer workflowRevision;
        private String workflowDecision;
        private String financeNodeId;
        private Long decisionActor;
        private Long settlementEmployeeUserId;
        private boolean callbackEffectExists;
    }
}
