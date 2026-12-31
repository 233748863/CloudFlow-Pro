package com.cloudflow.common.workflow.callback.handler;

import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;

/**
 * 审批结果处理器。业务服务通过实现该接口并注册为 Spring Bean，
 * 由 {@code DefaultWorkflowCallbackDispatcher} 按 businessType（兼容标准大写编码与历史别名）路由分发。
 */
public interface ApprovalResultHandler {

    /** 当前处理器支持的业务类型。 */
    String getSupportedBusinessType();

    /** 处理审批通过（APPROVED / AUTO_APPROVED）。 */
    void handleApproved(ApprovalResultDTO dto);

    /** 处理审批驳回（REJECTED）。 */
    void handleRejected(ApprovalResultDTO dto);

    /**
     * 处理非通过关闭终态（WITHDRAWN / TERMINATED / INVALIDATED / CANCELLED）。
     * 默认降级复用 {@link #handleRejected(ApprovalResultDTO)} 自动释放冻结预算、库存、档期与业务锁，
     * 业务方如有专属取消状态（如 CANCELLED/DRAFT）可按需覆写。
     */
    default void handleClosedWithoutApproval(ApprovalResultDTO dto) {
        handleRejected(dto);
    }
}
