package com.cloudflow.auth.automation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 无代码自动化流程编排步骤节点强类型定义。
 * 支持节点类型：
 * 控制类：CONDITION_BRANCH / DELAY / LOOP_COLLECTION
 * 动作类：SEND_NOTIFICATION / CREATE_OA_PROJECT_OR_TASK / CREATE_CRM_ACTIVITY_OR_ENROLL /
 *        START_WORKFLOW_INSTANCE / UPDATE_ENTITY_FIELD / HTTP_REQUEST
 */
@Data
public class AutoFlowStepDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "步骤节点 ID 不能为空")
    @Size(max = 64, message = "节点 ID 不能超过64个字符")
    private String nodeId;

    @NotBlank(message = "步骤节点名称不能为空")
    @Size(max = 128, message = "节点名称不能超过128个字符")
    private String nodeName;

    @NotBlank(message = "步骤节点类型不能为空")
    private String nodeType;

    /** CONDITION_BRANCH 条件组合逻辑：AND / OR */
    private String logicOperator;

    @Valid
    private List<AutoConditionItemDTO> conditions;

    /** DELAY 延时分钟数 */
    @Min(value = 1, message = "延时时长最小为1分钟")
    @Max(value = 43200, message = "延时时长最大为30天(43200分钟)")
    private Integer delayMinutes;

    /** LOOP_COLLECTION 数组字段路径（单次迭代硬上限 100 条） */
    @Size(max = 128, message = "集合字段路径不能超过128个字符")
    private String collectionField;

    /** SEND_NOTIFICATION 标题模板（支持 {{trigger.field}} 插值） */
    @Size(max = 256, message = "通知标题模板不能超过256个字符")
    private String titleTemplate;

    /** SEND_NOTIFICATION / 业务任务内容模板 */
    @Size(max = 2000, message = "正文模板不能超过2000个字符")
    private String contentTemplate;

    /** SEND_NOTIFICATION 接收人用户 ID 列表 */
    private List<Long> receiverUserIds;

    /** SEND_NOTIFICATION 通知渠道列表（INTERNAL/EMAIL/SMS/IM） */
    private List<String> channelTypes;

    /** 跨模块目标模块（OA/CRM/HR/WORKFLOW） */
    @Size(max = 32, message = "目标模块不能超过32个字符")
    private String targetModule;

    /** 目标动作编码（如 PROJECT/TASK/ACTIVITY/CADENCE/PROCESS_KEY） */
    @Size(max = 128, message = "目标动作编码不能超过128个字符")
    private String targetAction;

    /** UPDATE_ENTITY_FIELD 目标字段名（仅限白名单安全非财务字段） */
    @Size(max = 64, message = "目标字段名不能超过64个字符")
    private String entityField;

    /** UPDATE_ENTITY_FIELD 目标字段值模板 */
    @Size(max = 500, message = "目标字段值不能超过500个字符")
    private String entityValue;

    /** HTTP_REQUEST 出站 URL（受 SSRF 防护校验） */
    @Size(max = 512, message = "HTTP 目标 URL 不能超过512个字符")
    private String targetUrl;

    /** HTTP_REQUEST 方法（POST/PUT/GET） */
    @Size(max = 16, message = "HTTP 方法不能超过16个字符")
    private String httpMethod;

    /** 可选：该动作完成后派生的下游领域事件编码（自动携带 cascadeDepth+1） */
    @Size(max = 96, message = "派生事件编码不能超过96个字符")
    private String emittedEventType;

    /** 附加 JSON 配置文本 */
    @Size(max = 4000, message = "附加配置长度不能超过4000个字符")
    private String extraConfigJson;
}
