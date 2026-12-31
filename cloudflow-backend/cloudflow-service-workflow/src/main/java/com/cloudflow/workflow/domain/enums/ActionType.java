package com.cloudflow.workflow.domain.enums;

/**
 * 不可变审批轨迹动作类型枚举。
 */
public enum ActionType {
    SUBMIT("发起提交"),
    APPROVE("审批同意"),
    COMPLETE_HANDLING("完成办理"),
    REJECT("审批驳回"),
    REJECT_JUMP("退回指定节点"),
    TRANSFER("任务转办"),
    CONSULT("委派征询"),
    CONSULT_RETURN("征询回复"),
    ADD_SIGN("加签"),
    REMOVE_SIGN("减签"),
    WITHDRAW("发起撤回"),
    TERMINATE("强制终止"),
    PAUSE("流程挂起"),
    RESUME("流程恢复"),
    URGE("人工催办"),
    SYSTEM_REMIND("系统到期提醒"),
    COMMENT("协同评论"),
    AUTO_PASS("自动通过"),
    AUTO_REJECT("自动驳回"),
    AUTO_SKIP("规则跳过"),
    ESCALATE_REASSIGN("超时升级改派");

    private final String label;

    ActionType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
