package com.cloudflow.common.workflow.callback.registry;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 标准跨模块业务类型契约项（v2.1 统一注册中心，覆盖全站 50 类审批业务）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BusinessTypeDef {

    /** 权威标准业务类型编码（大写，如 OA_EXPENSE_CLAIM / HR_TIME_REQUEST / CRM_QUOTE）。 */
    private String code;

    /** 历史兼容别名集合（如 expense_claim / crm_quote），供过渡期归一化匹配。 */
    @Builder.Default
    private List<String> aliases = Collections.emptyList();

    /** 所属业务域：hr / oa / crm / auth / workflow（小写）。 */
    private String module;

    /** 业务表名（仅供文档与对账适配元数据参考，严禁跨服务直查 SQL）。 */
    private String businessTable;

    /** 业务表状态列名。 */
    @Builder.Default
    private String statusField = "status";

    /** 业务表流程实例 ID 列名。 */
    @Builder.Default
    private String processInstanceIdField = "process_instance_id";

    /** 业务表主键列名。 */
    @Builder.Default
    private String idField = "id";

    /** 对应回调 Redis Stream 键名。 */
    private String callbackStreamKey;

    /** 前端详情跳转路由模板（如 /expense/claim?bizId={id}），彻底消灭后端字符串猜测。 */
    private String detailRouteTemplate;

    /** 审批抽屉业务摘要卡字段中文标签映射（彻底消灭英文裸 Key 展示）。 */
    @Builder.Default
    private Map<String, String> summaryFieldLabels = Collections.emptyMap();

    /** 本审批阶段仍等待流程结果的业务状态。 */
    @Builder.Default
    private List<String> pendingStatuses = List.of("PENDING_APPROVAL", "PENDING", "APPROVING", "IN_APPROVAL", "SUBMITTED");

    /** 本审批阶段已经结束的业务状态。 */
    @Builder.Default
    private List<String> finishedStatuses = List.of("APPROVED", "REJECTED", "COMPLETED", "CANCELLED");

    /** 用于前端展示的可读名称（如“费用报销审批”）。 */
    private String displayName;
}
