package com.cloudflow.crm.service.impl;

import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmAssignmentRule;
import com.cloudflow.crm.domain.CrmLead;
import com.cloudflow.crm.domain.CrmTerritory;
import com.cloudflow.crm.mapper.CrmAssignmentRuleMapper;
import com.cloudflow.crm.mapper.CrmTerritoryMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 真实自动派单引擎（执行 ruleType = ASSIGN 的生效规则：支持按区域/行业/来源匹配与轮询/权重派单）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmAutoAssignmentEngine {

    private final CrmAssignmentRuleMapper assignmentRuleMapper;
    private final CrmTerritoryMapper territoryMapper;

    public record AssignmentResult(Long ownerId, Long ruleId, String ruleName) {
    }

    /**
     * 为新入库线索匹配生效的 ASSIGN 规则并计算应分配的负责人 ID。
     */
    public AssignmentResult assignLead(Long tenantId, CrmLead lead) {
        if (tenantId == null || lead == null) {
            return null;
        }
        List<CrmAssignmentRule> rules = assignmentRuleMapper.selectActiveByType(
                tenantId, CrmConstants.AssignmentRuleType.ASSIGN);
        if (rules == null || rules.isEmpty()) {
            return null;
        }
        LocalDate today = LocalDate.now();
        for (CrmAssignmentRule rule : rules) {
            if (!isRuleEffective(rule, today)) {
                continue;
            }
            if (!matchesLead(rule, lead)) {
                continue;
            }
            Long assignedUserId = pickAssignee(tenantId, rule, lead);
            if (assignedUserId != null) {
                assignmentRuleMapper.updateLastAssignedUser(tenantId, rule.getRuleId(), assignedUserId);
                log.info("自动派单引擎命中规则: tenantId={}, ruleId={}, ruleName={}, assignedUserId={}",
                        tenantId, rule.getRuleId(), rule.getRuleName(), assignedUserId);
                return new AssignmentResult(assignedUserId, rule.getRuleId(), rule.getRuleName());
            }
        }
        return null;
    }

    private boolean isRuleEffective(CrmAssignmentRule rule, LocalDate today) {
        if (rule.getEffectiveStart() != null && today.isBefore(rule.getEffectiveStart())) {
            return false;
        }
        if (rule.getEffectiveEnd() != null && today.isAfter(rule.getEffectiveEnd())) {
            return false;
        }
        return true;
    }

    private boolean matchesLead(CrmAssignmentRule rule, CrmLead lead) {
        if (rule.getTerritoryId() != null && !Objects.equals(rule.getTerritoryId(), lead.getTerritoryId())) {
            return false;
        }
        if (StringUtils.hasText(rule.getIndustry()) && !rule.getIndustry().equalsIgnoreCase(lead.getIndustry())) {
            return false;
        }
        if (StringUtils.hasText(rule.getSource()) && !rule.getSource().equalsIgnoreCase(lead.getSource())) {
            return false;
        }
        return true;
    }

    private Long pickAssignee(Long tenantId, CrmAssignmentRule rule, CrmLead lead) {
        String strategy = StringUtils.hasText(rule.getAssignStrategy())
                ? rule.getAssignStrategy().trim().toUpperCase()
                : "ROUND_ROBIN";
        if ("TERRITORY".equals(strategy)) {
            Long targetTerritoryId = lead.getTerritoryId() != null ? lead.getTerritoryId() : rule.getTerritoryId();
            if (targetTerritoryId != null) {
                CrmTerritory territory = territoryMapper.selectById(targetTerritoryId);
                if (territory != null && Objects.equals(tenantId, territory.getTenantId())
                        && Integer.valueOf(0).equals(territory.getDeleted())
                        && territory.getOwnerId() != null) {
                    return territory.getOwnerId();
                }
            }
        }
        List<Long> weightedPool = parseCandidatePool(rule.getCandidateUserIds(), "WEIGHTED".equals(strategy));
        if (weightedPool.isEmpty()) {
            return null;
        }
        Long lastUserId = rule.getLastAssignedUserId();
        if (lastUserId == null) {
            return weightedPool.get(0);
        }
        int lastIndex = weightedPool.indexOf(lastUserId);
        if (lastIndex < 0 || lastIndex + 1 >= weightedPool.size()) {
            return weightedPool.get(0);
        }
        return weightedPool.get(lastIndex + 1);
    }

    /**
     * 解析候选负责人列表：支持 "101,102,103" 或带权重的 "101:3,102:1"（WEIGHTED 时按权重展开轮询池）。
     */
    private List<Long> parseCandidatePool(String raw, boolean expandWeight) {
        List<Long> pool = new ArrayList<>();
        if (!StringUtils.hasText(raw)) {
            return pool;
        }
        String cleaned = raw.trim().replace("[", "").replace("]", "").replace("\"", "");
        String[] parts = cleaned.split("[,;\\s]+");
        for (String part : parts) {
            if (!StringUtils.hasText(part)) {
                continue;
            }
            String[] pair = part.split(":");
            try {
                Long userId = Long.parseLong(pair[0].trim());
                if (userId <= 0) {
                    continue;
                }
                int weight = 1;
                if (expandWeight && pair.length > 1) {
                    weight = Math.max(1, Math.min(20, Integer.parseInt(pair[1].trim())));
                }
                for (int i = 0; i < weight; i++) {
                    pool.add(userId);
                }
            } catch (NumberFormatException ignored) {
                // 跳过非法配置项
            }
        }
        return pool;
    }
}
