package com.cloudflow.oa.service.impl;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.common.datascope.DataScopeHandle;
import com.cloudflow.oa.domain.OaContractTeam;
import com.cloudflow.oa.mapper.OaContractMapper;
import com.cloudflow.oa.mapper.OaInvoiceReceiptMapper;
import com.cloudflow.oa.service.remote.OaCrmQueryClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * OA 关联 CRM 业务数据查询与聚合辅助服务（消除 OA 跨库直查 crm_* 表）。
 */
@Service
@RequiredArgsConstructor
public class OaCrmSupportService {

    private final OaCrmQueryClient crmQueryClient;
    private final OaContractMapper contractMapper;
    private final OaInvoiceReceiptMapper invoiceReceiptMapper;
    private final DataScopeHandle dataScopeHandle;

    public Set<Long> lockedCurrencyContractIds(Long tenantId, List<Long> contractIds) {
        if (tenantId == null || contractIds == null || contractIds.isEmpty()) {
            return Collections.emptySet();
        }
        List<Long> distinctIds = contractIds.stream().filter(Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            return Collections.emptySet();
        }
        Set<Long> locked = new LinkedHashSet<>();

        List<Long> outboxLocked = contractMapper.selectOutboxLockedContractIds(tenantId, distinctIds);
        if (outboxLocked != null) {
            locked.addAll(outboxLocked);
        }

        OaRemoteModels.ContractCurrencyLockReq req = new OaRemoteModels.ContractCurrencyLockReq();
        req.setTenantId(tenantId);
        req.setContractIds(distinctIds);
        R<OaRemoteModels.ContractCurrencyLockVO> crmRes = crmQueryClient.getContractCurrencyLocks(req);
        if (crmRes != null && crmRes.isSuccess() && crmRes.getData() != null) {
            OaRemoteModels.ContractCurrencyLockVO data = crmRes.getData();
            if (data.getLockedContractIds() != null) {
                locked.addAll(data.getLockedContractIds());
            }
            if (data.getReceivables() != null && !data.getReceivables().isEmpty()) {
                List<Long> receivableIds = data.getReceivables().stream()
                        .map(OaRemoteModels.ContractReceivableLinkVO::getReceivableId)
                        .filter(Objects::nonNull)
                        .distinct()
                        .toList();
                if (!receivableIds.isEmpty()) {
                    List<Long> writtenOffIds = contractMapper.selectWriteoffBusinessIds(tenantId, receivableIds);
                    if (writtenOffIds != null && !writtenOffIds.isEmpty()) {
                        Set<Long> writtenOffSet = new HashSet<>(writtenOffIds);
                        for (OaRemoteModels.ContractReceivableLinkVO link : data.getReceivables()) {
                            if (link != null && link.getReceivableId() != null && link.getContractId() != null
                                    && writtenOffSet.contains(link.getReceivableId())) {
                                locked.add(link.getContractId());
                            }
                        }
                    }
                }
            }
        }
        return locked;
    }

    public BigDecimal pendingWriteoffAmount(Long tenantId, Long receivableId) {
        if (tenantId == null || receivableId == null || receivableId <= 0) {
            return BigDecimal.ZERO;
        }
        List<OaInvoiceReceiptMapper.PendingWriteoffCandidate> candidates =
                invoiceReceiptMapper.selectPendingWriteoffCandidates(receivableId, tenantId);
        if (candidates == null || candidates.isEmpty()) {
            return BigDecimal.ZERO;
        }
        List<String> keys = candidates.stream()
                .map(row -> "OA_INVOICE_RECEIPT:" + row.getInvoiceId() + ":" + row.getWriteoffId())
                .distinct()
                .toList();
        OaRemoteModels.EventKeysReq req = new OaRemoteModels.EventKeysReq();
        req.setTenantId(tenantId);
        req.setEventKeys(keys);
        R<List<String>> existingRes = crmQueryClient.listExistingDealEventKeys(req);
        Set<String> existingKeys = existingRes != null && existingRes.isSuccess() && existingRes.getData() != null
                ? new HashSet<>(existingRes.getData())
                : Collections.emptySet();

        BigDecimal total = BigDecimal.ZERO;
        for (OaInvoiceReceiptMapper.PendingWriteoffCandidate candidate : candidates) {
            String key = "OA_INVOICE_RECEIPT:" + candidate.getInvoiceId() + ":" + candidate.getWriteoffId();
            if (!existingKeys.contains(key) && candidate.getWriteoffAmount() != null) {
                total = total.add(candidate.getWriteoffAmount());
            }
        }
        return total;
    }

    public OaRemoteModels.CustomerSummaryVO getCustomerSummary(Long tenantId, Long customerId) {
        if (tenantId == null || customerId == null || customerId <= 0) {
            return null;
        }
        R<OaRemoteModels.CustomerSummaryVO> res = crmQueryClient.getCustomerSummary(customerId, tenantId);
        return res != null && res.isSuccess() ? res.getData() : null;
    }

    public boolean matchesDataScope(Long scopeDeptId, Long scopeOwnerId) {
        DataScope scope = new DataScope();
        if (Boolean.TRUE.equals(dataScopeHandle.calcScope(scope))) {
            return true;
        }
        if (scope.getUserId() != null && Objects.equals(scope.getUserId(), scopeOwnerId)) {
            return true;
        }
        return scope.getDeptList() != null && scopeDeptId != null && scope.getDeptList().contains(scopeDeptId);
    }

    public List<OaContractTeam> toContractTeams(List<OaRemoteModels.DealTeamRowVO> rows) {
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        return rows.stream().map(this::toContractTeam).toList();
    }

    public OaContractTeam toContractTeam(OaRemoteModels.DealTeamRowVO row) {
        OaContractTeam entity = new OaContractTeam();
        entity.setTeamId(row.getTeamId());
        entity.setTenantId(row.getTenantId());
        entity.setBizType(row.getBizType());
        entity.setBizId(row.getBizId());
        entity.setTeamVersion(row.getTeamVersion());
        entity.setCurrentFlag(row.getCurrentFlag());
        entity.setSalesUserId(row.getSalesUserId());
        entity.setSalesUserName(row.getSalesUserName());
        entity.setDeptId(row.getDeptId());
        entity.setRoleType(row.getRoleType());
        entity.setAllocatedPercentage(row.getAllocatedPercentage());
        entity.setAllocatedAmount(row.getAllocatedAmount());
        entity.setCommissionRate(row.getCommissionRate());
        entity.setCommissionAmount(row.getCommissionAmount());
        entity.setRemark(row.getRemark());
        entity.setCreateBy(row.getCreateBy());
        entity.setCreateTime(row.getCreateTime());
        entity.setUpdateBy(row.getUpdateBy());
        entity.setUpdateTime(row.getUpdateTime());
        return entity;
    }

    public OaRemoteModels.DealTeamRowVO toDealTeamRowVO(OaContractTeam entity) {
        OaRemoteModels.DealTeamRowVO row = new OaRemoteModels.DealTeamRowVO();
        row.setTeamId(entity.getTeamId());
        row.setTenantId(entity.getTenantId());
        row.setBizType(entity.getBizType());
        row.setBizId(entity.getBizId());
        row.setTeamVersion(entity.getTeamVersion());
        row.setCurrentFlag(entity.getCurrentFlag());
        row.setSalesUserId(entity.getSalesUserId());
        row.setSalesUserName(entity.getSalesUserName());
        row.setDeptId(entity.getDeptId());
        row.setRoleType(entity.getRoleType());
        row.setAllocatedPercentage(entity.getAllocatedPercentage());
        row.setAllocatedAmount(entity.getAllocatedAmount());
        row.setCommissionRate(entity.getCommissionRate());
        row.setCommissionAmount(entity.getCommissionAmount());
        row.setRemark(entity.getRemark());
        row.setCreateBy(entity.getCreateBy());
        row.setCreateTime(entity.getCreateTime());
        row.setUpdateBy(entity.getUpdateBy());
        row.setUpdateTime(entity.getUpdateTime());
        return row;
    }
}
