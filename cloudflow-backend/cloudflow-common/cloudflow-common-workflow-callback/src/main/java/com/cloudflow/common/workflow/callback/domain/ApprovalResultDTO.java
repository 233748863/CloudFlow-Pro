package com.cloudflow.common.workflow.callback.domain;

import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * 工作流审批终态结果跨服务回写 DTO（v2.1 统一事务性 Outbox 终态协议）。
 *
 * <p>由 workflow 服务在流程进入任意终态后同事务落 Outbox 并异步发布至业务模块 Redis Stream，
 * 支持全 7 种终态：APPROVED / AUTO_APPROVED / REJECTED / WITHDRAWN / TERMINATED / INVALIDATED / CANCELLED。
 */
@Data
public class ApprovalResultDTO implements Serializable {

    private static final long serialVersionUID = 2L;

    /** Outbox 幂等事件 ID。 */
    private String eventId;

    /** 租户 ID。 */
    private Long tenantId;

    /** 流程实例 ID。 */
    private String processInstanceId;

    /** 业务类型编码（支持标准大写编码与历史别名自动归一化路由）。 */
    private String businessType;

    /** 业务主键 ID。 */
    private Long businessId;

    /** 业务单据编号。 */
    private String businessNo;

    /** 终态结果：APPROVED / AUTO_APPROVED / REJECTED / WITHDRAWN / TERMINATED / INVALIDATED / CANCELLED。 */
    private String approvalResult;

    /** 审批意见或终结说明。 */
    private String approvalComment;

    /** 撤回/终止/作废原因（非通过关闭终态透传）。 */
    private String terminalReason;

    /** 审批人/操作人 ID。 */
    private Long approverId;

    /** 审批人/操作人姓名。 */
    private String approverName;

    /** 终结时间戳（毫秒）。 */
    private Long approvalTime;

    /** 流程变量与回调上下文（透传 oaRequestToken / settlementRevision 等业务令牌）。 */
    private Map<String, Object> variables;

    /** 业务侧发起时传入的不可变回调上下文。 */
    private Map<String, Object> callbackContext;
}
