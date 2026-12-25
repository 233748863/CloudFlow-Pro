package com.cloudflow.crm.service.remote;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.crm.exception.CrmBusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * CRM 调用 OA 内部接口的强类型适配器，彻底替代跨库直查 oa_* 表。
 */
@Service
@RequiredArgsConstructor
public class CrmOaSupportHelper {

    private final RemoteOaCrmClient oaClient;

    public RemoteOaCrmClient.ContractVO getContract(Long contractId) {
        if (contractId == null || contractId <= 0) {
            return null;
        }
        R<RemoteOaCrmClient.ContractVO> res = oaClient.getContract(contractId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("OA 合同服务暂时不可用，无法查询合同");
        }
        return res.getData();
    }

    public List<RemoteOaCrmClient.ContractVO> listContractsByIds(List<Long> contractIds) {
        if (contractIds == null || contractIds.isEmpty()) {
            return List.of();
        }
        R<List<RemoteOaCrmClient.ContractVO>> res = oaClient.listContractsByIds(contractIds);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("OA 合同服务暂时不可用，无法批量查询合同");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public List<RemoteOaCrmClient.ContractVO> listContractsBySource(String sourceType, Long sourceId) {
        if (sourceType == null || sourceType.isBlank() || sourceId == null || sourceId <= 0) {
            return List.of();
        }
        R<List<RemoteOaCrmClient.ContractVO>> res = oaClient.listContractsBySource(sourceType, sourceId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("OA 合同服务暂时不可用，无法按来源查询合同");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public List<RemoteOaCrmClient.ContractVO> listContractsByCustomer(Long customerId) {
        if (customerId == null || customerId <= 0) {
            return List.of();
        }
        R<List<RemoteOaCrmClient.ContractVO>> res = oaClient.listContractsByCustomer(customerId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("OA 合同服务暂时不可用，无法查询客户合同");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public RemoteOaCrmClient.InvoiceVO getInvoice(Long invoiceId) {
        if (invoiceId == null || invoiceId <= 0) {
            return null;
        }
        R<RemoteOaCrmClient.InvoiceVO> res = oaClient.getInvoice(invoiceId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("OA 发票服务暂时不可用，无法查询发票");
        }
        return res.getData();
    }

    public List<RemoteOaCrmClient.InvoiceVO> listInvoicesByReceivable(Long receivableId) {
        if (receivableId == null || receivableId <= 0) {
            return List.of();
        }
        R<List<RemoteOaCrmClient.InvoiceVO>> res = oaClient.listInvoicesByReceivable(receivableId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("OA 发票服务暂时不可用，无法查询回款关联发票");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public List<RemoteOaCrmClient.InvoiceVO> listInvoicesByCustomer(Long customerId) {
        if (customerId == null || customerId <= 0) {
            return List.of();
        }
        R<List<RemoteOaCrmClient.InvoiceVO>> res = oaClient.listInvoicesByCustomer(customerId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("OA 发票服务暂时不可用，无法查询客户发票");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public RemoteOaCrmClient.WriteoffVO getWriteoff(Long writeoffId) {
        if (writeoffId == null || writeoffId <= 0) {
            return null;
        }
        R<RemoteOaCrmClient.WriteoffVO> res = oaClient.getWriteoff(writeoffId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("OA 发票核销服务暂时不可用");
        }
        return res.getData();
    }

    public BigDecimal getPendingInvoiceAmount(Long receivableId) {
        if (receivableId == null || receivableId <= 0) {
            return BigDecimal.ZERO;
        }
        R<BigDecimal> res = oaClient.getPendingInvoiceAmount(receivableId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("OA 发票核销服务暂时不可用，无法查询挂账金额");
        }
        return res.getData() == null ? BigDecimal.ZERO : res.getData();
    }

    public List<RemoteOaCrmClient.ProjectVO> listProjectsByCustomer(Long customerId) {
        if (customerId == null || customerId <= 0) {
            return List.of();
        }
        R<List<RemoteOaCrmClient.ProjectVO>> res = oaClient.listProjectsByCustomer(customerId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("OA 项目服务暂时不可用，无法查询客户项目");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public List<RemoteOaCrmClient.BudgetVO> listBudgetsByProjects(List<Long> projectIds) {
        if (projectIds == null || projectIds.isEmpty()) {
            return List.of();
        }
        R<List<RemoteOaCrmClient.BudgetVO>> res = oaClient.listBudgetsByProjects(projectIds);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("OA 预算服务暂时不可用，无法批量查询项目预算");
        }
        return res.getData() == null ? List.of() : res.getData();
    }
}
