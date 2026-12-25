package com.cloudflow.crm.enums;

import com.cloudflow.common.statemachine.core.StateEvent;

/**
 * CRM 线索生命周期事件枚举
 */
public enum CrmLeadEvent implements StateEvent {
    /** 联系 */
    CONTACT,
    /** 开始评估 */
    START_QUALIFY,
    /** 确认合格 */
    QUALIFY,
    /** 判定不合格 */
    DISQUALIFY,
    /** 转化为客户 */
    CONVERT
}
