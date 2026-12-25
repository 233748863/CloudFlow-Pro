package com.cloudflow.crm.enums;

import com.cloudflow.common.statemachine.annotation.DictBound;
import com.cloudflow.common.statemachine.core.StateValue;

/**
 * CRM 统一线索生命周期枚举：
 * NEW -> CONTACTED -> QUALIFYING -> QUALIFIED -> DISQUALIFIED / CONVERTED
 */
@DictBound("crm_lead_status")
public enum CrmLeadStatus implements StateValue {
    /** 新建 */
    NEW,
    /** 已联系 */
    CONTACTED,
    /** 资质评估中 */
    QUALIFYING,
    /** 已确认合格 */
    QUALIFIED,
    /** 已判定不合格 */
    DISQUALIFIED,
    /** 已转化 */
    CONVERTED
}
