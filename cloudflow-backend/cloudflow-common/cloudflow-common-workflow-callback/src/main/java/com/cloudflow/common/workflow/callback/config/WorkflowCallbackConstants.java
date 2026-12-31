package com.cloudflow.common.workflow.callback.config;

import java.util.Map;
import java.util.Set;

/**
 * 工作流回调跨服务共享常量与全终态语义工具（v2.1 支持全 7 种终态回调）。
 */
public final class WorkflowCallbackConstants {

    private WorkflowCallbackConstants() {
    }

    /** workflow 默认全局回写 Stream Key；业务侧应通过 properties 显式覆盖为独立通道。 */
    public static final String DEFAULT_APPROVAL_CALLBACK_STREAM_KEY = "workflow:stream:approval-callback";

    /** 回写操作人固定标识，业务侧写入 {@code updateBy} 字段时使用。 */
    public static final String WORKFLOW_UPDATE_BY = "workflow-stream";

    /** 正向终结：人工终审通过。 */
    public static final String RESULT_APPROVED = "APPROVED";

    /** 正向终结：规则或超时自动通过。 */
    public static final String RESULT_AUTO_APPROVED = "AUTO_APPROVED";

    /** 负向终结：审批驳回终结。 */
    public static final String RESULT_REJECTED = "REJECTED";

    /** 非通过关闭：发起人撤回。 */
    public static final String RESULT_WITHDRAWN = "WITHDRAWN";

    /** 非通过关闭：管理员强制终止。 */
    public static final String RESULT_TERMINATED = "TERMINATED";

    /** 非通过关闭：业务端撤单作废。 */
    public static final String RESULT_INVALIDATED = "INVALIDATED";

    /** 非通过关闭：父流程连带取消。 */
    public static final String RESULT_CANCELLED = "CANCELLED";

    public static final Set<String> POSITIVE_RESULTS = Set.of(RESULT_APPROVED, RESULT_AUTO_APPROVED);

    public static final Set<String> CLOSED_WITHOUT_APPROVAL_RESULTS = Set.of(
            RESULT_WITHDRAWN, RESULT_TERMINATED, RESULT_INVALIDATED, RESULT_CANCELLED);

    public static final Set<String> SUPPORTED_RESULTS = Set.of(
            RESULT_APPROVED, RESULT_AUTO_APPROVED, RESULT_REJECTED,
            RESULT_WITHDRAWN, RESULT_TERMINATED, RESULT_INVALIDATED, RESULT_CANCELLED);

    public static boolean isPositive(String result) {
        return result != null && POSITIVE_RESULTS.contains(result);
    }

    public static boolean isRejected(String result) {
        return RESULT_REJECTED.equals(result);
    }

    public static boolean isClosedWithoutApproval(String result) {
        return result != null && CLOSED_WITHOUT_APPROVAL_RESULTS.contains(result);
    }

    public static boolean isSupportedResult(String result) {
        return result != null && SUPPORTED_RESULTS.contains(result);
    }

    /**
     * 给流程变量补齐回调所需的元数据：业务类型、业务主键、业务编号、回写 Stream Key。
     */
    public static void applyCallbackMetadata(Map<String, Object> variables,
                                             String businessType,
                                             Long businessId,
                                             String businessNo,
                                             String callbackStreamKey) {
        if (variables == null) {
            return;
        }
        variables.put("businessType", businessType);
        variables.put("businessId", businessId);
        variables.put("businessNo", businessNo);
        variables.put("callbackStreamKey", callbackStreamKey);
    }
}
