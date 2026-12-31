package com.cloudflow.workflow.domain.dsl;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Data;

/**
 * 声明式参与人治理契约（彻底替代硬编码业务规则）。
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class GovernanceContract implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 不可变业务变量，禁止任何前端提交表单覆盖 */
    private Map<String, Object> immutableVariables = new LinkedHashMap<>();

    /** 强制回避人集合（在所有选人/加签/转办/代理/改派入口拦截） */
    private Set<Long> excludedUserIds = new LinkedHashSet<>();

    /** 服务端冻结节点审批人，禁止发起人覆盖与超时自动改派 */
    private Map<String, List<Long>> frozenNodeAssignees = new LinkedHashMap<>();

    /** 发起方锁定的预期流程定义ID（可选校验） */
    private String expectedDefinitionId;

    /** 发起方锁定的预期模型摘要 SHA-256（可选防篡改校验） */
    private String expectedModelDigest;

    /** 是否禁止发起人自审 */
    private Boolean forbidSelfApproval = Boolean.FALSE;

    /** 是否禁止代理代办 */
    private Boolean forbidAgentApproval = Boolean.FALSE;
}
