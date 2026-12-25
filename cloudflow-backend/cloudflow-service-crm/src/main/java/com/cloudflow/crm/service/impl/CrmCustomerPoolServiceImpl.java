package com.cloudflow.crm.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmAssignmentRule;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmCustomerPoolLog;
import com.cloudflow.crm.domain.dto.CrmCustomerAssignDTO;
import com.cloudflow.crm.mapper.CrmAssignmentRuleMapper;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.mapper.CrmCustomerPoolLogMapper;
import com.cloudflow.crm.service.ICrmCustomerPoolService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * 公海池应用服务（全部写操作统一委托唯一领域服务 {@link CrmCustomerPoolDomainService}，查询100%走XML）
 */
@Service
@RequiredArgsConstructor
public class CrmCustomerPoolServiceImpl implements ICrmCustomerPoolService {

    private final CrmCustomerMapper customerMapper;
    private final CrmCustomerPoolLogMapper poolLogMapper;
    private final CrmAssignmentRuleMapper assignmentRuleMapper;
    private final CrmCustomerPoolDomainService poolDomainService;

    @Override
    public PageResult<CrmCustomer> queryPool(CrmCustomer query, PageQuery pageQuery) {
        Long tenantId = CrmRecordSupport.tenantId();
        CrmCustomer safe = query == null ? new CrmCustomer() : query;
        return PageResult.build(customerMapper.selectPoolPage(
                pageQuery.build(),
                tenantId,
                safe.getCustomerName(),
                safe.getIndustry(),
                safe.getLevelCode(),
                safe.getCustomerTags()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean releaseToPool(Long customerId, String reason) {
        poolDomainService.releaseToPool(customerId, reason, CrmConstants.PoolAction.RELEASE, null, null, true);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean claimFromPool(Long customerId, String reason) {
        Long userId = UserContext.getUserId();
        String userName = StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system";
        poolDomainService.claimFromPool(customerId, userId, userName, UserContext.getDeptId(), null, reason, userName);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean assignFromPool(CrmCustomerAssignDTO assignDTO) {
        if (assignDTO == null || assignDTO.getCustomerId() == null) {
            throw new IllegalArgumentException("客户ID不能为空");
        }
        poolDomainService.assignFromPool(
                assignDTO.getCustomerId(),
                assignDTO.getOwnerId(),
                assignDTO.getOwnerName(),
                assignDTO.getDeptId(),
                assignDTO.getDeptName(),
                assignDTO.getReason(),
                null);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int triggerAutoRelease() {
        Long tenantId = CrmRecordSupport.tenantId();
        List<CrmAssignmentRule> rules = assignmentRuleMapper.selectActiveByType(
                tenantId, CrmConstants.AssignmentRuleType.AUTO_RELEASE);
        if (rules == null || rules.isEmpty()) {
            return 0;
        }
        LocalDate today = LocalDate.now();
        int released = 0;
        for (CrmAssignmentRule rule : rules) {
            if (rule.getEffectiveStart() != null && today.isBefore(rule.getEffectiveStart())) {
                continue;
            }
            if (rule.getEffectiveEnd() != null && today.isAfter(rule.getEffectiveEnd())) {
                continue;
            }
            if (rule.getInactiveDays() == null || rule.getInactiveDays() <= 0) {
                continue;
            }
            LocalDateTime threshold = LocalDateTime.now().minusDays(rule.getInactiveDays());
            List<CrmCustomer> targets = customerMapper.selectAutoReleaseCandidates(
                    tenantId, threshold, rule.getDeptId(), rule.getCustomerLevel(), rule.getCustomerTags());
            if (targets == null || targets.isEmpty()) {
                continue;
            }
            String reason = "自动回收规则 [" + rule.getRuleName() + "] 触发：连续 " + rule.getInactiveDays() + " 天未跟进";
            for (CrmCustomer target : targets) {
                poolDomainService.releaseToPool(
                        target.getCustomerId(), reason, CrmConstants.PoolAction.AUTO_RELEASE,
                        rule.getRuleId(), "system-job", false);
                released++;
            }
        }
        return released;
    }

    public int autoReleaseExpiredCustomers() {
        return triggerAutoRelease();
    }

    @Override
    public PageResult<CrmCustomerPoolLog> listLogs(Long customerId, PageQuery pageQuery) {
        Long tenantId = CrmRecordSupport.tenantId();
        return PageResult.build(poolLogMapper.selectLogPage(pageQuery.build(), tenantId, customerId));
    }
}
