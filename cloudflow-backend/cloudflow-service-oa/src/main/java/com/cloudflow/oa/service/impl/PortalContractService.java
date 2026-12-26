package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.PortalContractVO;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.security.portal.PortalIdentity;
import com.cloudflow.common.security.portal.PortalTokens;
import com.cloudflow.oa.mapper.PortalContractMapper;
import com.cloudflow.oa.service.remote.OaWorkflowQueryClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class PortalContractService {
    private final PortalTokens tokens;
    private final PortalContractMapper contracts;
    private final OaPortalIdentityVerifier portalIdentityVerifier;
    private final OaWorkflowQueryClient workflowQueryClient;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<PortalContractVO> list(String token, String keyword, int pageNum, int pageSize) {
        PortalIdentity identity = requireIdentity(token);
        if (pageNum < 1 || pageNum > 1_000_000 || pageSize < 1 || pageSize > 100
                || keyword != null && keyword.length() > 100) {
            throw new ServiceException("页码须为1至1000000，每页1至100条，搜索词最多100字符", 400);
        }
        String trimmedKeyword = keyword == null ? null : keyword.trim();
        LocalDateTime now = LocalDateTime.now();
        List<PortalContractMapper.ContractApprovalRef> candidates =
                contracts.approvalCandidates(identity, trimmedKeyword, now);
        List<Long> approvedIds = filterApprovedContractIds(identity.tenantId(), candidates, now);
        if (approvedIds.isEmpty()) {
            return PageResult.build(new Page<>(pageNum, pageSize));
        }
        return PageResult.build(contracts.opened(new Page<>(pageNum, pageSize), identity,
                trimmedKeyword, now, approvedIds));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PortalContractVO detail(String token, Long contractId) {
        PortalIdentity identity = requireIdentity(token);
        if (contractId == null || contractId <= 0) throw unavailable();
        LocalDateTime now = LocalDateTime.now();
        PortalContractMapper.ContractApprovalRef ref = contracts.approvalCandidate(identity, contractId, now);
        if (ref == null || !StringUtils.hasText(ref.instanceId())
                || filterApprovedContractIds(identity.tenantId(), List.of(ref), now).isEmpty()) {
            throw unavailable();
        }
        PortalContractVO result = contracts.detail(identity, contractId, now);
        if (result == null) throw unavailable();
        result.setTerms(contracts.terms(identity, contractId, now));
        result.setMilestones(contracts.milestones(identity, contractId, now));
        result.setPaymentSchedules(contracts.payments(identity, contractId, now));
        return result;
    }

    private List<Long> filterApprovedContractIds(Long tenantId,
            List<PortalContractMapper.ContractApprovalRef> candidates, LocalDateTime now) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        List<String> instanceIds = candidates.stream()
                .map(PortalContractMapper.ContractApprovalRef::instanceId)
                .filter(StringUtils::hasText)
                .distinct()
                .toList();
        if (instanceIds.isEmpty()) {
            return List.of();
        }
        R<List<OaRemoteModels.WfInstanceVO>> response = workflowQueryClient.batchInstances(tenantId, instanceIds);
        if (response == null || !response.isSuccess() || response.getData() == null) {
            return List.of();
        }
        Map<String, OaRemoteModels.WfInstanceVO> byId = new LinkedHashMap<>();
        for (OaRemoteModels.WfInstanceVO instance : response.getData()) {
            if (instance != null && StringUtils.hasText(instance.getInstanceId())) {
                byId.put(instance.getInstanceId(), instance);
            }
        }
        List<Long> approvedIds = new ArrayList<>();
        for (PortalContractMapper.ContractApprovalRef candidate : candidates) {
            if (candidate == null || candidate.contractId() == null || !StringUtils.hasText(candidate.instanceId())) {
                continue;
            }
            OaRemoteModels.WfInstanceVO instance = byId.get(candidate.instanceId());
            if (isApprovedContractInstance(instance, candidate.contractId(), now)) {
                approvedIds.add(candidate.contractId());
            }
        }
        return approvedIds;
    }

    private boolean isApprovedContractInstance(OaRemoteModels.WfInstanceVO instance, Long contractId, LocalDateTime now) {
        return instance != null
                && Objects.equals(instance.getBusinessKey(), "CONTRACT:" + contractId)
                && "biz_contract".equals(instance.getProcessDefKey())
                && ("PASSED".equals(instance.getStatus()) || "AUTO_PASSED".equals(instance.getStatus()))
                && instance.getEndTime() != null
                && !instance.getEndTime().isAfter(now);
    }

    private PortalIdentity requireIdentity(String token) {
        PortalIdentity identity = tokens.verify(token);
        if (identity == null || !Objects.equals(identity.tenantId(), UserContext.getTenantId())
                || !portalIdentityVerifier.isActive(identity)) {
            throw new ServiceException("门户登录状态已失效，请重新登录", 401);
        }
        return identity;
    }

    private static ServiceException unavailable() { return new ServiceException("合同不存在或尚未向客户开放", 404); }
}
