package com.cloudflow.oa.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.printing.PrintData;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.oa.domain.vo.ExpenseClaimVO;
import com.cloudflow.oa.domain.vo.PurchaseRequestVO;
import com.cloudflow.oa.mapper.BizPurchaseRequestMapper;
import com.cloudflow.oa.service.IExpenseClaimService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * OA 打印数据组装服务
 */
@Service
@RequiredArgsConstructor
public class OaPrintDataService {

    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() { };
    private static final Set<String> EXCLUDED_FIELDS = Set.of("tenantId", "deleted", "instanceId", "attachmentUrl");

    private final IExpenseClaimService expenses;
    private final BizPurchaseRequestMapper purchases;
    private final ObjectMapper objectMapper;

    public PrintData expense(Long id) {
        requireContext();
        ExpenseClaimVO claim = expenses.getClaimWithItems(id);
        if (claim == null || !Objects.equals(UserContext.getTenantId(), claim.getTenantId())
                || !Integer.valueOf(0).equals(claim.getDeleted())) {
            throw new ServiceException("报销单不存在或无权访问", 403);
        }
        return new PrintData(claim.getTenantId(), "EXPENSE_CLAIM", id.toString(), claim.getInstanceId(),
                "expense_claim:" + id, extractValues(claim));
    }

    public PrintData purchase(Long id) {
        requireContext();
        PurchaseRequestVO purchase = purchases.selectPrintableWithItems(id, UserContext.getTenantId(), DataScopeUtils.listScope());
        if (purchase == null || !Objects.equals(UserContext.getTenantId(), purchase.getTenantId())
                || !Integer.valueOf(0).equals(purchase.getDeleted())) {
            throw new ServiceException("采购单不存在或无权访问", 403);
        }
        return new PrintData(purchase.getTenantId(), "PURCHASE_ORDER", id.toString(), purchase.getInstanceId(),
                "purchase_request:" + id, extractValues(purchase));
    }

    private Map<String, Object> extractValues(Object entity) {
        Map<String, Object> values = objectMapper.convertValue(entity, MAP_TYPE);
        values.keySet().removeAll(EXCLUDED_FIELDS);
        return values;
    }

    private void requireContext() {
        if (UserContext.getTenantId() == null || UserContext.getUserId() == null) {
            throw new ServiceException("缺少当前用户或租户", 403);
        }
    }
}
