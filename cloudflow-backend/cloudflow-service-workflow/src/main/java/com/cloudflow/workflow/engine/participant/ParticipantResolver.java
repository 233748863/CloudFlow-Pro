package com.cloudflow.workflow.engine.participant;

import com.cloudflow.workflow.domain.dsl.GovernanceContract;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EscalationStopRule;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.enums.ApproverSource;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.engine.governance.GovernancePolicy;
import com.cloudflow.workflow.service.integration.WorkflowDirectoryService;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 11 类审批人/办理人全覆盖解析器（支持表单所选部门主管、4 种多级主管封顶规则、声明式治理回避与冻结保护）。
 */
@Component
@RequiredArgsConstructor
public class ParticipantResolver {

    private final WorkflowDirectoryService directoryService;
    private final GovernancePolicy governancePolicy;

    public List<Long> resolve(Long tenantId, NodeDef node, Long startUserId, Long startDeptId,
                              Map<String, Object> variables, Map<String, List<Long>> initiatorSelected,
                              GovernanceContract governance) {
        if (node == null) {
            return Collections.emptyList();
        }
        // 1. 服务端声明式冻结审批人拥有最高优先级（不可被发起人自选覆盖）
        List<Long> frozen = governancePolicy.getFrozenAssignees(governance, node.getId());
        if (!frozen.isEmpty()) {
            return filterActiveAndGovernance(tenantId, frozen, governance);
        }

        NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
        String sourceRaw = cfg.getApproverSource() != null && !cfg.getApproverSource().isBlank()
                ? cfg.getApproverSource() : cfg.getHandlerSource();
        ApproverSource source = ApproverSource.parseOrDefault(sourceRaw, ApproverSource.DEPT_MANAGER);

        List<Long> rawCandidates = switch (source) {
            case USER, USERS -> cfg.getApproverIds() != null ? cfg.getApproverIds() : List.of();
            case ROLE -> resolveByRoles(tenantId, cfg.getRoleCodes());
            case DEPT -> resolveByDepts(tenantId, cfg.getDeptIds());
            case DEPT_MANAGER -> resolveDeptManager(tenantId, startUserId, startDeptId);
            case FORM_DEPT_MANAGER -> resolveFormDeptManager(tenantId, cfg.getFormDeptField(), variables);
            case MULTI_LEVEL_MANAGER -> resolveMultiLevelManagers(tenantId, startUserId, startDeptId, cfg.getEscalationStopRule());
            case INITIATOR -> startUserId != null ? List.of(startUserId) : List.of();
            case INITIATOR_SELECTED -> resolveInitiatorSelected(node.getId(), initiatorSelected);
            case VARIABLE_USER -> resolveVariableUsers(cfg.getFormUserField(), variables);
            case FROZEN_FROM_CALLER -> frozen;
        };

        return filterActiveAndGovernance(tenantId, rawCandidates, governance);
    }

    private List<Long> resolveByRoles(Long tenantId, List<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = new ArrayList<>();
        for (DirectoryUserVO user : directoryService.listUsersByRoleCodes(tenantId, roleCodes)) {
            if (user.getUserId() != null) {
                ids.add(user.getUserId());
            }
        }
        return ids;
    }

    private List<Long> resolveByDepts(Long tenantId, List<Long> deptIds) {
        if (deptIds == null || deptIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = new ArrayList<>();
        for (DirectoryUserVO user : directoryService.listUsersByDeptIds(tenantId, deptIds)) {
            if (user.getUserId() != null) {
                ids.add(user.getUserId());
            }
        }
        return ids;
    }

    private List<Long> resolveDeptManager(Long tenantId, Long startUserId, Long startDeptId) {
        Long deptId = startDeptId;
        if (deptId == null && startUserId != null) {
            DirectoryUserVO starter = directoryService.getUser(tenantId, startUserId);
            if (starter != null) {
                deptId = starter.getDeptId();
            }
        }
        if (deptId == null) {
            return Collections.emptyList();
        }
        List<DirectoryDeptVO> chain = directoryService.getDeptChain(tenantId, deptId);
        for (DirectoryDeptVO dept : chain) {
            if (dept.getLeaderUserId() != null && !Objects.equals(dept.getLeaderUserId(), startUserId)) {
                return List.of(dept.getLeaderUserId());
            }
        }
        if (!chain.isEmpty() && chain.get(0).getLeaderUserId() != null) {
            return List.of(chain.get(0).getLeaderUserId());
        }
        return Collections.emptyList();
    }

    private List<Long> resolveFormDeptManager(Long tenantId, String formDeptField, Map<String, Object> variables) {
        if (formDeptField == null || formDeptField.isBlank() || variables == null) {
            return Collections.emptyList();
        }
        Object raw = variables.get(formDeptField);
        if (raw == null && variables.get("form") instanceof Map<?, ?> formMap) {
            raw = formMap.get(formDeptField);
        }
        List<Long> deptIds = extractLongList(raw);
        Set<Long> leaders = new LinkedHashSet<>();
        for (Long deptId : deptIds) {
            List<DirectoryDeptVO> chain = directoryService.getDeptChain(tenantId, deptId);
            for (DirectoryDeptVO dept : chain) {
                if (dept.getLeaderUserId() != null) {
                    leaders.add(dept.getLeaderUserId());
                    break;
                }
            }
        }
        return new ArrayList<>(leaders);
    }

    /**
     * 连续多级主管解析，支持 4 种封顶模式：MAX_LEVEL / UNTIL_JOB_LEVEL / UNTIL_ROLE / UNTIL_DEPT_DEPTH。
     */
    private List<Long> resolveMultiLevelManagers(Long tenantId, Long startUserId, Long startDeptId,
                                                 EscalationStopRule stopRule) {
        Long deptId = startDeptId;
        if (deptId == null && startUserId != null) {
            DirectoryUserVO starter = directoryService.getUser(tenantId, startUserId);
            if (starter != null) {
                deptId = starter.getDeptId();
            }
        }
        if (deptId == null) {
            return Collections.emptyList();
        }
        List<DirectoryDeptVO> chain = directoryService.getDeptChain(tenantId, deptId);
        if (chain.isEmpty()) {
            return Collections.emptyList();
        }

        String rawMode = (stopRule != null && stopRule.getMode() != null) ? stopRule.getMode().trim().toUpperCase() : "MAX_LEVEL";
        String mode = switch (rawMode) {
            case "JOB_LEVEL" -> "UNTIL_JOB_LEVEL";
            case "ROLE" -> "UNTIL_ROLE";
            case "DEPT_DEPTH" -> "UNTIL_DEPT_DEPTH";
            default -> rawMode;
        };
        int maxLevel = (stopRule != null && stopRule.getMaxLevel() != null && stopRule.getMaxLevel() > 0)
                ? stopRule.getMaxLevel() : 3;

        List<Long> candidateLeaders = new ArrayList<>();
        for (DirectoryDeptVO dept : chain) {
            if (dept.getLeaderUserId() != null && !Objects.equals(dept.getLeaderUserId(), startUserId)) {
                candidateLeaders.add(dept.getLeaderUserId());
            }
        }
        Map<Long, Integer> jobLevels = "UNTIL_JOB_LEVEL".equalsIgnoreCase(mode)
                ? directoryService.getUserJobLevels(tenantId, candidateLeaders)
                : Collections.emptyMap();

        Set<Long> selected = new LinkedHashSet<>();
        for (int i = 0; i < chain.size(); i++) {
            DirectoryDeptVO dept = chain.get(i);
            Long leaderId = dept.getLeaderUserId();
            if (leaderId == null || Objects.equals(leaderId, startUserId)) {
                continue;
            }
            selected.add(leaderId);
            if ("MAX_LEVEL".equalsIgnoreCase(mode) && selected.size() >= maxLevel) {
                break;
            }
            if ("UNTIL_JOB_LEVEL".equalsIgnoreCase(mode) && stopRule != null && stopRule.getStopJobLevel() != null) {
                Integer lv = jobLevels.get(leaderId);
                if (lv != null && lv >= stopRule.getStopJobLevel()) {
                    break;
                }
            }
            if ("UNTIL_ROLE".equalsIgnoreCase(mode) && stopRule != null && stopRule.getStopRoleCode() != null) {
                Set<String> roles = directoryService.getUserRoleKeys(tenantId, leaderId);
                if (roles.contains(stopRule.getStopRoleCode())) {
                    break;
                }
            }
            if ("UNTIL_DEPT_DEPTH".equalsIgnoreCase(mode) && stopRule != null && stopRule.getStopDeptDepth() != null) {
                int depthFromRoot = computeDeptDepth(dept);
                if (depthFromRoot <= stopRule.getStopDeptDepth()) {
                    break;
                }
            }
        }
        return new ArrayList<>(selected);
    }

    private int computeDeptDepth(DirectoryDeptVO dept) {
        if (dept.getAncestors() == null || dept.getAncestors().isBlank()) {
            return 1;
        }
        return dept.getAncestors().split(",").length;
    }

    private List<Long> resolveInitiatorSelected(String nodeKey, Map<String, List<Long>> selected) {
        if (selected == null || !selected.containsKey(nodeKey)) {
            return Collections.emptyList();
        }
        List<Long> ids = selected.get(nodeKey);
        return ids == null ? Collections.emptyList() : ids;
    }

    private List<Long> resolveVariableUsers(String field, Map<String, Object> variables) {
        if (field == null || field.isBlank() || variables == null) {
            return Collections.emptyList();
        }
        Object raw = variables.get(field);
        if (raw == null && variables.get("form") instanceof Map<?, ?> formMap) {
            raw = formMap.get(field);
        }
        return extractLongList(raw);
    }

    private List<Long> extractLongList(Object raw) {
        if (raw == null) {
            return Collections.emptyList();
        }
        Set<Long> ids = new LinkedHashSet<>();
        if (raw instanceof Number num) {
            ids.add(num.longValue());
        } else if (raw instanceof Collection<?> col) {
            for (Object item : col) {
                Long parsed = parseLongSafe(item);
                if (parsed != null) {
                    ids.add(parsed);
                }
            }
        } else {
            for (String token : String.valueOf(raw).split(",")) {
                Long parsed = parseLongSafe(token.trim());
                if (parsed != null) {
                    ids.add(parsed);
                }
            }
        }
        return new ArrayList<>(ids);
    }

    private Long parseLongSafe(Object val) {
        if (val instanceof Number n) {
            return n.longValue();
        }
        if (val == null) {
            return null;
        }
        try {
            return Long.parseLong(String.valueOf(val).trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private List<Long> filterActiveAndGovernance(Long tenantId, Collection<Long> rawIds, GovernanceContract governance) {
        List<Long> afterGov = governancePolicy.filterExcluded(governance, rawIds);
        if (afterGov.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, DirectoryUserVO> users = directoryService.getUsersByIds(tenantId, afterGov);
        List<Long> active = new ArrayList<>();
        for (Long uid : afterGov) {
            DirectoryUserVO user = users.get(uid);
            if (user != null && user.isActive()) {
                active.add(uid);
            }
        }
        return active;
    }
}
