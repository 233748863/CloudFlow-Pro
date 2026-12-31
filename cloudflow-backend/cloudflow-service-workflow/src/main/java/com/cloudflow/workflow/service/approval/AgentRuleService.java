package com.cloudflow.workflow.service.approval;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.AgentRuleSaveReq;
import com.cloudflow.workflow.domain.entity.WfAgentRule;
import com.cloudflow.workflow.domain.entity.WfDefinition;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.AgentPreviewVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.AgentRuleVO;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfAgentRuleMapper;
import com.cloudflow.workflow.mapper.WfDefinitionMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.integration.WorkflowDirectoryService;
import com.cloudflow.workflow.service.integration.WorkflowNotificationService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 个人审批代理与协办规则全量 CRUD、影响预览与在途任务同步服务。
 */
@Service
@RequiredArgsConstructor
public class AgentRuleService {

    private final WfAgentRuleMapper agentRuleMapper;
    private final WfTaskMapper taskMapper;
    private final WfDefinitionMapper definitionMapper;
    private final WorkflowDirectoryService directoryService;
    private final WorkflowNotificationService notificationService;
    private final ObjectMapper objectMapper;

    public List<AgentRuleVO> listMyRules(Long tenantId, Long userId) {
        List<WfAgentRule> rules = agentRuleMapper.selectByPrincipal(tenantId, userId);
        List<AgentRuleVO> result = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (WfAgentRule rule : rules) {
            result.add(toVO(tenantId, rule, now));
        }
        return result;
    }

    public AgentPreviewVO previewRule(Long tenantId, Long userId, AgentRuleSaveReq req) {
        validateRequest(userId, req);
        AgentPreviewVO vo = new AgentPreviewVO();
        List<WfTask> myTodos = taskMapper.selectTodoByAssignee(tenantId, userId);
        vo.setAffectedTodoCount(myTodos.size());
        vo.setAgentCurrentTodoLoad(taskMapper.countTodoByAssignee(tenantId, req.getAgentUserId()));
        List<WfAgentRule> existing = agentRuleMapper.selectByPrincipal(tenantId, userId);
        for (WfAgentRule r : existing) {
            if ("ACTIVE".equals(r.getStatus())
                    && !req.getEndTime().isBefore(r.getStartTime())
                    && !req.getStartTime().isAfter(r.getEndTime())) {
                vo.getConflicts().add("与既有代理规则（代理人：" + r.getAgentUserName() + "）生效时间存在重叠");
            }
        }
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public AgentRuleVO createRule(Long tenantId, Long userId, AgentRuleSaveReq req) {
        validateRequest(userId, req);
        LocalDateTime now = LocalDateTime.now();
        WfAgentRule rule = new WfAgentRule();
        rule.setRuleId("agr_" + UUID.randomUUID().toString().replace("-", ""));
        rule.setTenantId(tenantId);
        rule.setPrincipalUserId(userId);
        rule.setPrincipalUserName(directoryService.getUserDisplayName(tenantId, userId));
        rule.setAgentUserId(req.getAgentUserId());
        rule.setAgentUserName(directoryService.getUserDisplayName(tenantId, req.getAgentUserId()));
        rule.setAgentMode(req.getAgentMode() != null ? req.getAgentMode() : "AGENT");
        rule.setDefinitionIdsJson(writeDefIds(req.getDefinitionIds()));
        rule.setStartTime(req.getStartTime());
        rule.setEndTime(req.getEndTime());
        rule.setReason(req.getReason());
        rule.setStatus(req.getStatus() != null ? req.getStatus() : "ACTIVE");
        rule.setCreateBy(UserContext.getUserName());
        rule.setCreateTime(now);
        rule.setUpdateBy(UserContext.getUserName());
        rule.setUpdateTime(now);
        agentRuleMapper.insert(rule);

        if ("ACTIVE".equals(rule.getStatus()) && isNowWithin(rule, now)) {
            syncTodoTasksForRule(rule);
        }
        return toVO(tenantId, rule, now);
    }

    @Transactional(rollbackFor = Exception.class)
    public AgentRuleVO updateRule(Long tenantId, Long userId, String ruleId, AgentRuleSaveReq req) {
        WfAgentRule rule = requireOwned(tenantId, userId, ruleId);
        validateRequest(userId, req);
        LocalDateTime now = LocalDateTime.now();

        rule.setAgentUserId(req.getAgentUserId());
        rule.setAgentUserName(directoryService.getUserDisplayName(tenantId, req.getAgentUserId()));
        rule.setAgentMode(req.getAgentMode() != null ? req.getAgentMode() : "AGENT");
        rule.setDefinitionIdsJson(writeDefIds(req.getDefinitionIds()));
        rule.setStartTime(req.getStartTime());
        rule.setEndTime(req.getEndTime());
        rule.setReason(req.getReason());
        if (req.getStatus() != null) {
            rule.setStatus(req.getStatus());
        }
        rule.setUpdateBy(UserContext.getUserName());
        rule.setUpdateTime(now);
        agentRuleMapper.updateById(rule);

        releaseTasksForRule(rule);
        if ("ACTIVE".equals(rule.getStatus()) && isNowWithin(rule, now)) {
            syncTodoTasksForRule(rule);
        }
        return toVO(tenantId, rule, now);
    }

    @Audit(name = "删除审批代理规则", spel = "#ruleId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteRule(Long tenantId, Long userId, String ruleId) {
        WfAgentRule rule = requireOwned(tenantId, userId, ruleId);
        releaseTasksForRule(rule);
        agentRuleMapper.deleteById(ruleId);
    }

    public boolean canRead(WfTask task, Long userId) {
        if (task == null || userId == null) {
            return false;
        }
        if (Objects.equals(task.getAssigneeId(), userId)) {
            return true;
        }
        if (!Objects.equals(task.getProxyUserId(), userId) || task.getAgentRuleId() == null) {
            return false;
        }
        WfAgentRule rule = agentRuleMapper.selectById(task.getAgentRuleId());
        return rule != null && "ACTIVE".equals(rule.getStatus()) && isNowWithin(rule, LocalDateTime.now());
    }

    public void syncTodoTasksForRule(WfAgentRule rule) {
        List<WfTask> todos = taskMapper.selectTodoByAssignee(rule.getTenantId(), rule.getPrincipalUserId());
        for (WfTask task : todos) {
            if (task.getProxyUserId() == null) {
                task.setProxyUserId(rule.getAgentUserId());
                task.setProxyUserName(rule.getAgentUserName());
                task.setAgentRuleId(rule.getRuleId());
                taskMapper.updateById(task);
                notificationService.publishImCardSyncInTx(rule.getTenantId(), "AGENT_CHANGED",
                        task.getInstanceId(), task.getTaskId(),
                        List.of(rule.getPrincipalUserId(), rule.getAgentUserId()));
            }
        }
    }

    public void releaseTasksForRule(WfAgentRule rule) {
        List<WfTask> proxied = taskMapper.selectTodoByAgentRule(rule.getTenantId(), rule.getRuleId());
        for (WfTask task : proxied) {
            Long oldProxy = task.getProxyUserId();
            task.setProxyUserId(null);
            task.setProxyUserName(null);
            task.setAgentRuleId(null);
            taskMapper.updateById(task);
            List<Long> affected = new ArrayList<>();
            if (task.getAssigneeId() != null) {
                affected.add(task.getAssigneeId());
            }
            if (oldProxy != null) {
                affected.add(oldProxy);
            }
            notificationService.publishImCardSyncInTx(rule.getTenantId(), "AGENT_RELEASED",
                    task.getInstanceId(), task.getTaskId(), affected);
        }
    }

    private WfAgentRule requireOwned(Long tenantId, Long userId, String ruleId) {
        WfAgentRule rule = agentRuleMapper.selectById(ruleId);
        if (rule == null || !Objects.equals(rule.getTenantId(), tenantId)
                || !Objects.equals(rule.getPrincipalUserId(), userId)) {
            throw WorkflowException.notFound("代理规则不存在或无权操作");
        }
        return rule;
    }

    private void validateRequest(Long principalId, AgentRuleSaveReq req) {
        if (req == null || req.getAgentUserId() == null) {
            throw WorkflowException.validationError("请选择代理人");
        }
        if (Objects.equals(principalId, req.getAgentUserId())) {
            throw WorkflowException.validationError("不能设置自己为自己的审批代理人");
        }
        if (req.getStartTime() == null || req.getEndTime() == null || !req.getEndTime().isAfter(req.getStartTime())) {
            throw WorkflowException.validationError("代理结束时间必须晚于开始时间");
        }
    }

    private boolean isNowWithin(WfAgentRule rule, LocalDateTime now) {
        return rule.getStartTime() != null && rule.getEndTime() != null
                && !now.isBefore(rule.getStartTime()) && now.isBefore(rule.getEndTime());
    }

    private AgentRuleVO toVO(Long tenantId, WfAgentRule rule, LocalDateTime now) {
        AgentRuleVO vo = new AgentRuleVO();
        vo.setRuleId(rule.getRuleId());
        vo.setPrincipalUserId(rule.getPrincipalUserId());
        vo.setPrincipalUserName(rule.getPrincipalUserName());
        vo.setAgentUserId(rule.getAgentUserId());
        vo.setAgentUserName(rule.getAgentUserName());
        vo.setAgentMode(rule.getAgentMode());
        vo.setStartTime(rule.getStartTime());
        vo.setEndTime(rule.getEndTime());
        vo.setReason(rule.getReason());
        vo.setStatus(rule.getStatus());
        vo.setActiveNow("ACTIVE".equals(rule.getStatus()) && isNowWithin(rule, now));
        vo.setAgentTodoLoad(taskMapper.countTodoByAssignee(tenantId, rule.getAgentUserId()));
        List<String> defIds = readDefIds(rule.getDefinitionIdsJson());
        vo.setDefinitionIds(defIds);
        if (!defIds.isEmpty()) {
            List<WfDefinition> defs = definitionMapper.selectByIds(tenantId, defIds);
            Map<String, String> nameMap = new HashMap<>();
            for (WfDefinition d : defs) {
                nameMap.put(d.getDefinitionId(), d.getProcessName());
            }
            for (String id : defIds) {
                vo.getDefinitionNames().add(nameMap.getOrDefault(id, id));
            }
        }
        return vo;
    }

    private String writeDefIds(List<String> ids) {
        try {
            return objectMapper.writeValueAsString(ids != null ? ids : List.of());
        } catch (Exception ignored) {
            return "[]";
        }
    }

    private List<String> readDefIds(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception ignored) {
            return List.of();
        }
    }
}
