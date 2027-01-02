package com.cloudflow.crm.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.dto.customer.CrmCustomerCreateDTO;
import com.cloudflow.crm.domain.dto.customer.CrmCustomerQueryDTO;
import com.cloudflow.crm.domain.vo.customer.CrmCustomerDrawerVO;
import com.cloudflow.crm.domain.vo.customer.CrmCustomerListItemVO;
import com.cloudflow.crm.domain.vo.customer.CrmCustomerPageVO;
import com.cloudflow.crm.mapper.CrmCustomerViewMapper;
import com.cloudflow.crm.metadata.dto.CrmCustomFieldFilterQueryDTO;
import com.cloudflow.crm.metadata.service.CrmCustomFieldValueService;
import com.cloudflow.crm.metadata.vo.CrmCustomFieldFilterResultVO;
import com.cloudflow.crm.service.CrmCustomerViewService;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.remote.RemoteOaService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * CRM 客户列表与 360 详情抽屉纯只读聚合服务实现（严禁 GET 写库，严禁跨库 SQL）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmCustomerViewServiceImpl implements CrmCustomerViewService {

    private final CrmCustomerViewMapper customerViewMapper;
    private final ICrmCustomerService crmCustomerService;
    private final CrmSensitiveAccessService crmSensitiveAccessService;
    private final RemoteOaService remoteOaService;
    private final CrmCustomFieldValueService customFieldValueService;
    private final ObjectMapper objectMapper;

    @Override
    public CrmCustomerPageVO queryCustomerPage(CrmCustomerQueryDTO query) {
        Long tenantId = requireTenantId();
        Long userId = requireUserId();
        CrmCustomerQueryDTO safeQuery = query != null ? query : new CrmCustomerQueryDTO();
        // 不信任外部直传的 matchedCustomerIds，统一由 customFilterJson 在服务端安全求值
        safeQuery.setMatchedCustomerIds(null);
        int pageNum = safeQuery.getPageNum() == null || safeQuery.getPageNum() < 1 ? 1 : safeQuery.getPageNum();
        int pageSize = safeQuery.getPageSize() == null || safeQuery.getPageSize() < 1
                ? 20 : Math.min(safeQuery.getPageSize(), 100);
        if (StringUtils.hasText(safeQuery.getFilterView())) {
            safeQuery.setFilterView(safeQuery.getFilterView().trim().toUpperCase(Locale.ROOT));
        } else {
            safeQuery.setFilterView("ALL");
        }

        boolean emptyCustomMatch = false;
        if (StringUtils.hasText(safeQuery.getCustomFilterJson())) {
            CrmCustomFieldFilterQueryDTO filterQuery = parseCustomFilter(safeQuery.getCustomFilterJson());
            if (filterQuery != null && filterQuery.getConditions() != null && !filterQuery.getConditions().isEmpty()) {
                CrmCustomFieldFilterResultVO filterResult = customFieldValueService.filterRecordIds("CUSTOMER", filterQuery);
                if (Boolean.TRUE.equals(filterResult.getFilterApplied())) {
                    List<Long> matchedIds = filterResult.getMatchedRecordIds();
                    if (matchedIds == null || matchedIds.isEmpty()) {
                        emptyCustomMatch = true;
                    } else {
                        safeQuery.setMatchedCustomerIds(matchedIds);
                    }
                }
            }
        }

        CrmCustomerPageVO.FilterCounts counts = customerViewMapper.selectFilterCounts(tenantId, userId);
        List<CrmCustomerPageVO.TerritoryOption> territories = customerViewMapper.selectTerritoryOptions(tenantId);

        CrmCustomerPageVO vo = new CrmCustomerPageVO();
        if (emptyCustomMatch) {
            vo.setItems(Collections.emptyList());
            vo.setTotal(0L);
        } else {
            Page<CrmCustomerListItemVO> pageRequest = new Page<>(pageNum, pageSize);
            Page<CrmCustomerListItemVO> pageResult =
                    customerViewMapper.selectCustomerPage(pageRequest, tenantId, userId, safeQuery);
            vo.setItems(pageResult.getRecords() != null ? pageResult.getRecords() : Collections.emptyList());
            vo.setTotal(pageResult.getTotal());
        }
        vo.setPageNum(pageNum);
        vo.setPageSize(pageSize);
        vo.setCounts(counts != null ? counts : new CrmCustomerPageVO.FilterCounts());
        vo.setTerritories(territories != null ? territories : Collections.emptyList());
        return vo;
    }

    private CrmCustomFieldFilterQueryDTO parseCustomFilter(String rawJson) {
        try {
            return objectMapper.readValue(rawJson, CrmCustomFieldFilterQueryDTO.class);
        } catch (Exception ex) {
            throw new ServiceException("自定义字段筛选条件格式无效", ErrorCodeConstants.BAD_REQUEST);
        }
    }

    @Override
    public CrmCustomerDrawerVO getCustomerDrawer(Long customerId) {
        Long tenantId = requireTenantId();
        // 复用权限边界校验（纯读校验），但不触发任何写库健康度重算
        CrmCustomerDrawerVO.Overview overview = customerViewMapper.selectCustomerOverview(tenantId, customerId);
        if (overview == null) {
            throw new ServiceException("客户不存在或无权访问", ErrorCodeConstants.NOT_FOUND);
        }
        overview.setCanViewPlaintext(crmSensitiveAccessService.canRevealCustomer(overview.getOwnerId()));
        overview.setCanViewContactPlaintext(crmSensitiveAccessService.canRevealContact(overview.getOwnerId()));

        List<CrmCustomerDrawerVO.ContactItem> contacts = customerViewMapper.selectContacts(tenantId, customerId);
        List<CrmCustomerDrawerVO.ActivityItem> activities = customerViewMapper.selectActivities(tenantId, customerId, 30);
        List<CrmCustomerDrawerVO.OpportunityItem> opportunities = customerViewMapper.selectOpportunities(tenantId, customerId);
        List<CrmCustomerDrawerVO.QuoteItem> quotes = customerViewMapper.selectQuotes(tenantId, customerId);
        List<CrmCustomerDrawerVO.ReceivableItem> receivables = customerViewMapper.selectReceivables(tenantId, customerId);
        CrmCustomerDrawerVO.CreditInfo credit = customerViewMapper.selectCreditInfo(tenantId, customerId);

        List<CrmCustomerDrawerVO.ContactItem> safeContacts = contacts != null ? contacts : Collections.emptyList();
        List<CrmCustomerDrawerVO.ActivityItem> safeActivities = activities != null ? activities : Collections.emptyList();
        List<CrmCustomerDrawerVO.OpportunityItem> safeOpportunities = opportunities != null ? opportunities : Collections.emptyList();
        List<CrmCustomerDrawerVO.QuoteItem> safeQuotes = quotes != null ? quotes : Collections.emptyList();
        List<CrmCustomerDrawerVO.ReceivableItem> safeReceivables = receivables != null ? receivables : Collections.emptyList();

        List<String> degradedModules = new ArrayList<>();
        List<CrmCustomerDrawerVO.ContractItem> contracts = loadRemoteContracts(customerId, degradedModules);

        BigDecimal openOppAmount = BigDecimal.ZERO;
        int openOppCount = 0;
        for (CrmCustomerDrawerVO.OpportunityItem opp : safeOpportunities) {
            String stage = opp.getStage() != null ? opp.getStage().toUpperCase(Locale.ROOT) : "";
            if (!"WON".equals(stage) && !"LOST".equals(stage)) {
                openOppCount++;
                if (opp.getExpectedAmount() != null) {
                    openOppAmount = openOppAmount.add(opp.getExpectedAmount());
                }
            }
        }

        BigDecimal planned = BigDecimal.ZERO;
        BigDecimal received = BigDecimal.ZERO;
        BigDecimal outstanding = BigDecimal.ZERO;
        for (CrmCustomerDrawerVO.ReceivableItem rec : safeReceivables) {
            if (rec.getPlannedAmount() != null) {
                planned = planned.add(rec.getPlannedAmount());
            }
            if (rec.getReceivedAmount() != null) {
                received = received.add(rec.getReceivedAmount());
            }
            if (rec.getOutstandingAmount() != null) {
                outstanding = outstanding.add(rec.getOutstandingAmount());
            }
        }

        if (credit != null) {
            credit.setUsedAmount(outstanding);
            if (credit.getCreditLimit() != null) {
                credit.setAvailableAmount(credit.getCreditLimit().subtract(outstanding));
            }
        }

        CrmCustomerDrawerVO.SummaryMetrics metrics = new CrmCustomerDrawerVO.SummaryMetrics();
        metrics.setContactCount(safeContacts.size());
        metrics.setActivityCount(safeActivities.size());
        metrics.setOpenOpportunityCount(openOppCount);
        metrics.setOpenOpportunityAmount(openOppAmount);
        metrics.setQuoteCount(safeQuotes.size());
        metrics.setContractCount(contracts.size());
        metrics.setTotalReceivablePlanned(planned);
        metrics.setTotalReceivableReceived(received);
        metrics.setTotalReceivableOutstanding(outstanding);

        CrmCustomerDrawerVO drawer = new CrmCustomerDrawerVO();
        drawer.setOverview(overview);
        drawer.setMetrics(metrics);
        drawer.setContacts(safeContacts);
        drawer.setActivities(safeActivities);
        drawer.setOpportunities(safeOpportunities);
        drawer.setQuotes(safeQuotes);
        drawer.setContracts(contracts);
        drawer.setReceivables(safeReceivables);
        drawer.setCredit(credit);
        drawer.setDegradedModules(degradedModules);
        return drawer;
    }

    @Override
    public Long createCustomer(CrmCustomerCreateDTO dto) {
        CrmCustomer entity = new CrmCustomer();
        entity.setCustomerName(dto.getCustomerName().trim());
        entity.setCustomerType(StringUtils.hasText(dto.getCustomerType()) ? dto.getCustomerType().trim() : "ENTERPRISE");
        entity.setIndustry(dto.getIndustry());
        entity.setLevelCode(StringUtils.hasText(dto.getLevelCode()) ? dto.getLevelCode().trim() : "B");
        entity.setSource(dto.getSource());
        entity.setCustomerTags(dto.getCustomerTags());
        entity.setTerritoryId(dto.getTerritoryId());
        entity.setPhone(dto.getPhone());
        entity.setEmail(dto.getEmail());
        entity.setProvince(dto.getProvince());
        entity.setCity(dto.getCity());
        entity.setAddress(dto.getAddress());
        entity.setRemark(dto.getRemark());
        boolean created = crmCustomerService.createCustomer(entity);
        if (!created) {
            throw new ServiceException("新增客户失败", ErrorCodeConstants.INTERNAL_SERVER_ERROR);
        }
        return entity.getCustomerId();
    }

    private List<CrmCustomerDrawerVO.ContractItem> loadRemoteContracts(Long customerId, List<String> degradedModules) {
        try {
            R<PageResult<RemoteOaService.ContractInfo>> res = remoteOaService.listContracts(1, 50, customerId, null);
            if (res == null || !res.isSuccess()) {
                degradedModules.add("oa-contracts");
                return Collections.emptyList();
            }
            if (res.getData() == null || res.getData().getItems() == null) {
                return Collections.emptyList();
            }
            List<CrmCustomerDrawerVO.ContractItem> list = new ArrayList<>();
            for (RemoteOaService.ContractInfo info : res.getData().getItems()) {
                CrmCustomerDrawerVO.ContractItem item = new CrmCustomerDrawerVO.ContractItem();
                item.setContractId(info.getContractId());
                item.setContractNo(info.getContractNo());
                item.setContractName(info.getContractName());
                item.setAmount(info.getAmount());
                item.setCurrency("CNY");
                item.setStatus(info.getStatus());
                list.add(item);
            }
            return list;
        } catch (RuntimeException ex) {
            log.warn("加载客户关联 OA 合同失败，标记降级: customerId={}, err={}", customerId, ex.getMessage());
            degradedModules.add("oa-contracts");
            return Collections.emptyList();
        }
    }

    private Long requireTenantId() {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null) {
            throw new ServiceException("缺少租户上下文", ErrorCodeConstants.UNAUTHORIZED);
        }
        return tenantId;
    }

    private Long requireUserId() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new ServiceException("用户未登录", ErrorCodeConstants.UNAUTHORIZED);
        }
        return userId;
    }
}
