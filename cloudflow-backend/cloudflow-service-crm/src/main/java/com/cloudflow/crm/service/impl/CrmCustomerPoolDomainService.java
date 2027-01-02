package com.cloudflow.crm.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.redis.lock.DistributedLock;
import com.cloudflow.crm.config.CrmEventStreamConstants;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmAssignmentRule;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmCustomerPoolLog;
import com.cloudflow.crm.mapper.CrmAssignmentRuleMapper;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.mapper.CrmCustomerPoolLogMapper;
import com.cloudflow.crm.service.CrmEventPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * CRM 公海池进出唯一领域服务。
 *
 * <p>无论直通领取/释放还是工作流审批回调，均统一通过本服务原子同步更新
 * {@code pool_flag}、{@code status}、{@code owner_id}、{@code dept_id}、{@code pooled_time}，
 * 强制校验单人持有上限 {@code CLAIM_LIMIT} 与负责人权限，并写入 {@code crm_customer_pool_log}。</p>
 */
@Service
@RequiredArgsConstructor
public class CrmCustomerPoolDomainService {

    private final CrmCustomerMapper customerMapper;
    private final CrmCustomerPoolLogMapper poolLogMapper;
    private final CrmAssignmentRuleMapper assignmentRuleMapper;
    private final CrmEventPublisher crmEventPublisher;

    @Transactional(rollbackFor = Exception.class)
    @DistributedLock(key = "'crm:pool:customer:' + #customerId", waitMs = 300, leaseMs = 5000)
    public CrmCustomer releaseToPool(Long customerId, String reason, String actionType,
                                     Long ruleId, String operatorBy, boolean enforceOwnerCheck) {
        CrmCustomer customer = loadActiveCustomer(customerId);
        if (CrmConstants.CustomerPoolFlag.IN_POOL.equals(customer.getPoolFlag())) {
            throw new IllegalArgumentException("客户已经在公海中");
        }
        if (enforceOwnerCheck) {
            Long currentUserId = UserContext.getUserId();
            boolean isAdminOrManager = cn.dev33.satoken.stp.StpUtil.hasRole("admin")
                    || cn.dev33.satoken.stp.StpUtil.hasPermission("crm:customer-pool:assign");
            if (!isAdminOrManager && !Objects.equals(currentUserId, customer.getOwnerId())) {
                throw new IllegalArgumentException("仅客户负责人或主管可将客户释放至公海");
            }
        }
        LocalDateTime now = LocalDateTime.now();
        String effectiveOperator = StringUtils.hasText(operatorBy) ? operatorBy : currentUserName();
        int updated = customerMapper.releaseToPoolAtomic(
                customer.getTenantId(),
                customer.getCustomerId(),
                customer.getOwnerId(),
                customer.getOwnerName(),
                effectiveOperator,
                now);
        if (updated != 1) {
            throw new IllegalArgumentException("客户状态已变更，释放至公海失败，请刷新重试");
        }
        String logAction = StringUtils.hasText(actionType) ? actionType : CrmConstants.PoolAction.RELEASE;
        writePoolLog(customer, logAction, customer.getOwnerId(), customer.getOwnerName(),
                null, null, ruleId, reason, effectiveOperator, now);
        publishOwnerChanged(customer, logAction, customer.getOwnerId(), customer.getOwnerName(), null, null);
        return customerMapper.selectById(customerId);
    }

    @Transactional(rollbackFor = Exception.class)
    @DistributedLock(key = "'crm:pool:customer:' + #customerId", waitMs = 300, leaseMs = 5000)
    public CrmCustomer claimFromPool(Long customerId, Long claimantId, String claimantName,
                                     Long claimantDeptId, String claimantDeptName,
                                     String reason, String operatorBy) {
        CrmCustomer customer = loadActiveCustomer(customerId);
        if (!CrmConstants.CustomerPoolFlag.IN_POOL.equals(customer.getPoolFlag())) {
            throw new IllegalArgumentException("客户不在公海中，无法领取");
        }
        if (claimantId == null) {
            throw new IllegalArgumentException("领取人身份缺失，无法领取公海客户");
        }
        String effectiveClaimantName = StringUtils.hasText(claimantName) ? claimantName : "user:" + claimantId;
        enforceReclaimCooldown(customer, claimantId);
        enforceClaimLimit(customer.getTenantId(), claimantId, customer);

        LocalDateTime now = LocalDateTime.now();
        String effectiveOperator = StringUtils.hasText(operatorBy) ? operatorBy : effectiveClaimantName;
        int updated = customerMapper.claimFromPoolAtomic(
                customer.getTenantId(),
                customer.getCustomerId(),
                claimantId,
                effectiveClaimantName,
                claimantDeptId,
                claimantDeptName,
                effectiveOperator,
                now);
        if (updated != 1) {
            throw new IllegalArgumentException("公海客户已被其他同事抢先领取，请刷新重试");
        }
        writePoolLog(customer, CrmConstants.PoolAction.CLAIM, null, null,
                claimantId, effectiveClaimantName, null, reason, effectiveOperator, now);
        publishOwnerChanged(customer, CrmConstants.PoolAction.CLAIM,
                customer.getOwnerId(), customer.getOwnerName(), claimantId, effectiveClaimantName);
        return customerMapper.selectById(customerId);
    }

    @Transactional(rollbackFor = Exception.class)
    @DistributedLock(key = "'crm:pool:customer:' + #customerId", waitMs = 300, leaseMs = 5000)
    public CrmCustomer assignFromPool(Long customerId, Long toOwnerId, String toOwnerName,
                                      Long toDeptId, String toDeptName, String reason, String operatorBy) {
        if (toOwnerId == null || !StringUtils.hasText(toOwnerName)) {
            throw new IllegalArgumentException("指派必须指定新负责人");
        }
        CrmCustomer customer = loadActiveCustomer(customerId);
        LocalDateTime now = LocalDateTime.now();
        String effectiveOperator = StringUtils.hasText(operatorBy) ? operatorBy : currentUserName();
        Long targetDeptId = toDeptId != null ? toDeptId : customer.getDeptId();
        String targetDeptName = StringUtils.hasText(toDeptName) ? toDeptName : customer.getDeptName();
        int updated = customerMapper.assignOwnerAtomic(
                customer.getTenantId(),
                customer.getCustomerId(),
                toOwnerId,
                toOwnerName,
                targetDeptId,
                targetDeptName,
                effectiveOperator,
                now);
        if (updated != 1) {
            throw new IllegalArgumentException("客户指派失败，请刷新重试");
        }
        writePoolLog(customer, CrmConstants.PoolAction.ASSIGN,
                customer.getOwnerId(), customer.getOwnerName(),
                toOwnerId, toOwnerName, null, reason, effectiveOperator, now);
        publishOwnerChanged(customer, CrmConstants.PoolAction.ASSIGN,
                customer.getOwnerId(), customer.getOwnerName(), toOwnerId, toOwnerName);
        return customerMapper.selectById(customerId);
    }

    public void enforceReclaimCooldown(CrmCustomer customer, Long claimantId) {
        if (customer == null || claimantId == null
                || customer.getOriginalOwnerId() == null
                || !Objects.equals(claimantId, customer.getOriginalOwnerId())
                || customer.getPooledTime() == null) {
            return;
        }
        int cooldownDays = 7;
        List<CrmAssignmentRule> rules = assignmentRuleMapper.selectActiveByType(
                customer.getTenantId(), CrmConstants.AssignmentRuleType.CLAIM_LIMIT);
        LocalDate today = LocalDate.now();
        if (rules != null) {
            for (CrmAssignmentRule rule : rules) {
                if (ruleMatchCustomer(rule, customer, today)
                        && rule.getInactiveDays() != null
                        && rule.getInactiveDays() > 0) {
                    cooldownDays = Math.max(cooldownDays, rule.getInactiveDays());
                }
            }
        }
        LocalDateTime unlockAt = customer.getPooledTime().plusDays(cooldownDays);
        if (unlockAt.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("您是该客户原负责人，入公海后需冷却 " + cooldownDays + " 天才可重新领取");
        }
    }

    public void enforceClaimLimit(Long tenantId, Long userId, CrmCustomer customer) {
        List<CrmAssignmentRule> rules = assignmentRuleMapper.selectActiveByType(
                tenantId, CrmConstants.AssignmentRuleType.CLAIM_LIMIT);
        if (rules == null || rules.isEmpty()) {
            return;
        }
        LocalDate today = LocalDate.now();
        for (CrmAssignmentRule rule : rules) {
            if (!ruleMatchCustomer(rule, customer, today)) {
                continue;
            }
            if (rule.getMaxPerOwner() == null || rule.getMaxPerOwner() <= 0) {
                continue;
            }
            long ownedCount = customerMapper.countOwnedActiveCustomers(tenantId, userId);
            if (ownedCount >= rule.getMaxPerOwner()) {
                throw new IllegalArgumentException("已达到单人持有上限：" + rule.getMaxPerOwner() + "，无法领取更多公海客户");
            }
        }
    }

    public boolean ruleMatchCustomer(CrmAssignmentRule rule, CrmCustomer customer, LocalDate today) {
        if (rule.getEffectiveStart() != null && today.isBefore(rule.getEffectiveStart())) {
            return false;
        }
        if (rule.getEffectiveEnd() != null && today.isAfter(rule.getEffectiveEnd())) {
            return false;
        }
        if (rule.getDeptId() != null && !Objects.equals(rule.getDeptId(), customer.getDeptId())) {
            return false;
        }
        if (StringUtils.hasText(rule.getCustomerLevel())
                && !rule.getCustomerLevel().equalsIgnoreCase(customer.getLevelCode())) {
            return false;
        }
        if (StringUtils.hasText(rule.getCustomerTags())) {
            List<String> expected = Arrays.stream(rule.getCustomerTags().split(","))
                    .map(String::trim).filter(StringUtils::hasText).toList();
            String actualTags = customer.getCustomerTags() == null ? "" : customer.getCustomerTags();
            boolean anyMatched = expected.stream().anyMatch(actualTags::contains);
            if (!anyMatched) {
                return false;
            }
        }
        return true;
    }

    private CrmCustomer loadActiveCustomer(Long customerId) {
        if (customerId == null) {
            throw new IllegalArgumentException("客户ID不能为空");
        }
        CrmCustomer customer = customerMapper.selectById(customerId);
        if (customer == null || !CrmConstants.DelFlag.NORMAL.equals(customer.getDeleted())) {
            throw new IllegalArgumentException("客户不存在");
        }
        return customer;
    }

    private void writePoolLog(CrmCustomer customer, String actionType,
                              Long fromOwnerId, String fromOwnerName,
                              Long toOwnerId, String toOwnerName,
                              Long ruleId, String reason,
                              String operatorBy, LocalDateTime now) {
        CrmCustomerPoolLog logEntry = new CrmCustomerPoolLog();
        logEntry.setTenantId(customer.getTenantId());
        logEntry.setCustomerId(customer.getCustomerId());
        logEntry.setCustomerName(customer.getCustomerName());
        logEntry.setActionType(actionType);
        logEntry.setFromOwnerId(fromOwnerId);
        logEntry.setFromOwnerName(fromOwnerName);
        logEntry.setToOwnerId(toOwnerId);
        logEntry.setToOwnerName(toOwnerName);
        logEntry.setRuleId(ruleId);
        logEntry.setReason(reason);
        logEntry.setDeleted(CrmConstants.DelFlag.NORMAL);
        logEntry.setCreateBy(operatorBy);
        logEntry.setCreateTime(now);
        logEntry.setUpdateBy(operatorBy);
        logEntry.setUpdateTime(now);
        poolLogMapper.insert(logEntry);
    }

    private void publishOwnerChanged(CrmCustomer customer, String action,
                                     Long fromOwnerId, String fromOwnerName,
                                     Long toOwnerId, String toOwnerName) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("customerId", customer.getCustomerId());
        fields.put("customerName", customer.getCustomerName());
        fields.put("action", action);
        fields.put("fromOwnerId", fromOwnerId);
        fields.put("fromOwnerName", fromOwnerName);
        if (toOwnerId != null) {
            fields.put("toOwnerId", toOwnerId);
            fields.put("toOwnerName", toOwnerName);
        }
        crmEventPublisher.publish(CrmEventStreamConstants.EVENT_CUSTOMER_OWNER_CHANGED,
                customer.getTenantId(), fields);
    }

    private String currentUserName() {
        return StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system";
    }
}
