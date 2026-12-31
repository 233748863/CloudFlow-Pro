package com.cloudflow.workflow.domain.dsl;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 前后端同构标准 WorkflowGraphDSL v2 强类型协议。
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class WorkflowGraphDsl implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer schemaVersion = 2;
    private String preferredMode = "SIMPLE";
    private String layoutDirection = "TB";
    private List<NodeDef> nodes = new ArrayList<>();
    private List<EdgeDef> edges = new ArrayList<>();
    private GraphSettings settings = new GraphSettings();

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class NodeDef implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private String type;
        private String title;
        private Position position = new Position();
        private NodeConfig config = new NodeConfig();
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Position implements Serializable {
        private static final long serialVersionUID = 1L;
        private double x;
        private double y;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class NodeConfig implements Serializable {
        private static final long serialVersionUID = 1L;

        // ===== 审批与经办通用配置 =====
        private String approverSource;
        private String handlerSource;
        private List<Long> approverIds = new ArrayList<>();
        private List<String> roleCodes = new ArrayList<>();
        private List<Long> deptIds = new ArrayList<>();
        private String formDeptField;
        private String formUserField;
        private EscalationStopRule escalationStopRule;
        private InitiatorSelectConfig initiatorSelectConfig;
        private String signMode = "SINGLE";
        private Integer passPercent = 100;
        private WeightConfig weightConfig;
        private String emptyAssigneePolicy = "BLOCK";
        private String selfApprovalPolicy = "ALLOW";
        private VerificationConfig verification;
        private NodeActionsConfig actions;
        private SlaConfig sla;

        // ===== 经办 HANDLING 专用 =====
        private List<String> requiredFields = new ArrayList<>();
        private String voucherHint;
        private Boolean allowReturnForSupplement = Boolean.TRUE;
        private Boolean requireSignature = Boolean.FALSE;

        // ===== 抄送 CC 专用 =====
        private Boolean allowInitiatorExtraCc = Boolean.FALSE;

        // ===== 网关 GATEWAY 专用 =====
        private String joinStrategy = "ALL";

        // ===== 定时 TIMER 专用 =====
        private String timerMode = "RELATIVE";
        private Integer delayMinutes;
        private String timerCalendarMode = "NATURAL";
        private String targetDateField;
        private String absoluteTime;
        private String cronExpr;

        // ===== HTTP 触发器专用 =====
        private String httpMethod = "POST";
        private String httpUrl;
        private String secretAlias;
        private Map<String, String> headers = new LinkedHashMap<>();
        private String bodyTemplate;
        private String execMode = "ASYNC";
        private Integer timeoutMs = 5000;
        private String failurePolicy = "TO_DLQ";

        // ===== 安全脚本 SCRIPT 专用 =====
        private String scriptLang = "GROOVY";
        private String scriptBody;
        private String outputVariable;

        // ===== 子流程 SUB_PROCESS 专用 =====
        private String subProcessKey;
        private String subProcessMode = "SYNC";
        private Map<String, String> inputMapping = new LinkedHashMap<>();
        private Map<String, String> outputMapping = new LinkedHashMap<>();

        // ===== 通知推送 NOTIFICATION 专用 =====
        private List<String> channels = new ArrayList<>();
        private String botSecretAlias;
        private String botPlatform;
        private List<String> emailTargets = new ArrayList<>();
        private String emailField;
        private List<Long> notifyUserIds = new ArrayList<>();
        private String templateTitle;
        private String templateMarkdown;
        private String triggerTiming = "ON_PASS";
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class EscalationStopRule implements Serializable {
        private static final long serialVersionUID = 1L;
        private String mode = "MAX_LEVEL";
        private Integer maxLevel = 2;
        private Integer stopJobLevel;
        private String stopRoleCode;
        private Integer stopDeptDepth;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class InitiatorSelectConfig implements Serializable {
        private static final long serialVersionUID = 1L;
        private String candidateType = "ALL";
        private List<Long> candidateIds = new ArrayList<>();
        private Integer min = 1;
        private Integer max = 5;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WeightConfig implements Serializable {
        private static final long serialVersionUID = 1L;
        private String mode = "CUSTOM";
        private BigDecimal passWeight = BigDecimal.ONE;
        private List<MemberWeight> customWeights = new ArrayList<>();
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class MemberWeight implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long userId;
        private BigDecimal weight = BigDecimal.ONE;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class VerificationConfig implements Serializable {
        private static final long serialVersionUID = 1L;
        private Boolean requireSignature = Boolean.FALSE;
        private Boolean allowReuseSignature = Boolean.TRUE;
        private String secondaryAuth = "NONE";
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class NodeActionsConfig implements Serializable {
        private static final long serialVersionUID = 1L;
        private Boolean allowReject = Boolean.TRUE;
        private List<String> rejectStrategies = new ArrayList<>(List.of(
                "TO_INITIATOR", "TO_PREVIOUS_NODE", "TO_SPECIFIED_NODE", "RETURN_TO_CURRENT", "TERMINATE"));
        private Boolean recalculateOnRoutingFieldChange = Boolean.TRUE;
        private Boolean allowTransfer = Boolean.TRUE;
        private Boolean allowConsult = Boolean.TRUE;
        private Boolean allowAddSign = Boolean.TRUE;
        private Boolean allowRemoveSign = Boolean.TRUE;
        private Boolean commentRequiredOnApprove = Boolean.FALSE;
        private Boolean commentRequiredOnReject = Boolean.TRUE;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SlaConfig implements Serializable {
        private static final long serialVersionUID = 1L;
        private Boolean enabled = Boolean.FALSE;
        private Integer durationMinutes = 1440;
        private String calendarMode = "NATURAL";
        private String timeoutAction = "NOTIFY";
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class EdgeDef implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private String source;
        private String target;
        private String label;
        private Integer priority = 1;
        private Boolean isDefault = Boolean.FALSE;
        private ConditionGroup conditionGroup;
        private String conditionExpr;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ConditionGroup implements Serializable {
        private static final long serialVersionUID = 1L;
        private String logic = "AND";
        private List<ConditionRule> rules = new ArrayList<>();
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ConditionRule implements Serializable {
        private static final long serialVersionUID = 1L;
        private String field;
        private String operator;
        private Object value;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GraphSettings implements Serializable {
        private static final long serialVersionUID = 1L;
        private String titleTemplate = "{starterName}-{processName}-{date}";
        private String dedupMode = "NONE";
        private DuplicateGuardConfig duplicateGuard;
        private Boolean allowInitiatorWithdraw = Boolean.TRUE;
        private Boolean allowApproverRecall = Boolean.FALSE;
        private Boolean allowUrgentUrge = Boolean.TRUE;
        private Integer urgeCooldownMinutes = 60;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DuplicateGuardConfig implements Serializable {
        private static final long serialVersionUID = 1L;
        private Boolean enabled = Boolean.FALSE;
        private String mode = "UNIQUE_FIELDS";
        private List<String> uniqueFields = new ArrayList<>();
        private String dateRangeField;
        private List<String> scopeStatuses = new ArrayList<>(List.of("RUNNING", "PASSED", "AUTO_PASSED"));
        private String conflictMessage = "已存在冲突的同类申请，请勿重复提交";
    }
}
