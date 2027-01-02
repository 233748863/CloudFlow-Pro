package com.cloudflow.crm.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.controller.CrmQuoteController;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmOpportunity;
import com.cloudflow.crm.domain.CrmQuote;
import com.cloudflow.crm.domain.CrmReceivable;
import com.cloudflow.crm.domain.CrmRenewal;
import com.cloudflow.crm.domain.dto.customer.CrmCustomerQueryDTO;
import com.cloudflow.crm.domain.vo.customer.CrmCustomerPageVO;
import com.cloudflow.crm.mapper.CrmAssignmentRuleMapper;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.mapper.CrmCustomerPoolLogMapper;
import com.cloudflow.crm.mapper.CrmCustomerViewMapper;
import com.cloudflow.crm.mapper.CrmOpportunityMapper;
import com.cloudflow.crm.mapper.CrmReceivableMapper;
import com.cloudflow.crm.mapper.CrmRenewalMapper;
import com.cloudflow.crm.metadata.dto.CrmCustomFieldFilterQueryDTO;
import com.cloudflow.crm.metadata.service.CrmCustomFieldValueService;
import com.cloudflow.crm.metadata.vo.CrmCustomFieldFilterResultVO;
import com.cloudflow.crm.service.CrmEventPublisher;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.ICrmQuoteService;
import com.cloudflow.crm.service.remote.RemoteOaService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CrmPhase1StopBleedingTest {

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void poolDomainEnforcesOriginalOwnerReclaimCooldown() {
        CrmCustomerMapper customerMapper = mock(CrmCustomerMapper.class);
        CrmCustomerPoolLogMapper poolLogMapper = mock(CrmCustomerPoolLogMapper.class);
        CrmAssignmentRuleMapper ruleMapper = mock(CrmAssignmentRuleMapper.class);
        CrmEventPublisher eventPublisher = mock(CrmEventPublisher.class);

        CrmCustomerPoolDomainService service = new CrmCustomerPoolDomainService(
                customerMapper, poolLogMapper, ruleMapper, eventPublisher);

        CrmCustomer customer = new CrmCustomer();
        customer.setCustomerId(10L);
        customer.setTenantId(100000L);
        customer.setDeleted(0);
        customer.setPoolFlag(CrmConstants.CustomerPoolFlag.IN_POOL);
        customer.setOriginalOwnerId(88L);
        customer.setPooledTime(LocalDateTime.now().minusDays(2));
        when(customerMapper.selectById(10L)).thenReturn(customer);
        when(ruleMapper.selectActiveByType(100000L, CrmConstants.AssignmentRuleType.CLAIM_LIMIT)).thenReturn(List.of());

        assertThrows(IllegalArgumentException.class,
                () -> service.claimFromPool(10L, 88L, "原负责人", 1L, "销售部", "抢单", "原负责人"));
        verify(customerMapper, never()).claimFromPoolAtomic(anyLong(), anyLong(), anyLong(), anyString(), any(), any(), anyString(), any());
    }

    @Test
    void quoteControllerBlocksDeletingApprovedOrContractLinkedQuotes() {
        ICrmQuoteService quoteService = mock(ICrmQuoteService.class);
        CrmQuoteController controller = new CrmQuoteController(quoteService);

        CrmQuote approvedQuote = new CrmQuote();
        approvedQuote.setQuoteId(1L);
        approvedQuote.setQuoteNo("BJ202701020001");
        approvedQuote.setStatus(CrmConstants.QuoteStatus.APPROVED);
        when(quoteService.getAccessibleQuote(1L)).thenReturn(approvedQuote);

        R<Void> approvedRes = controller.remove(List.of(1L));
        assertFalse(approvedRes.isSuccess());

        CrmQuote contractLinkedQuote = new CrmQuote();
        contractLinkedQuote.setQuoteId(2L);
        contractLinkedQuote.setQuoteNo("BJ202701020002");
        contractLinkedQuote.setStatus(CrmConstants.QuoteStatus.DRAFT);
        contractLinkedQuote.setContractId(999L);
        when(quoteService.getAccessibleQuote(2L)).thenReturn(contractLinkedQuote);

        R<Void> linkedRes = controller.remove(List.of(2L));
        assertFalse(linkedRes.isSuccess());
        verify(quoteService, never()).updateBatchById(any());
    }

    @Test
    void renewalApprovalSetsClosedOpportunityStatusAndSkipsPrematureReceivable() {
        CrmRenewalMapper renewalMapper = mock(CrmRenewalMapper.class);
        CrmOpportunityMapper opportunityMapper = mock(CrmOpportunityMapper.class);
        CrmReceivableMapper receivableMapper = mock(CrmReceivableMapper.class);
        RemoteOaService oaService = mock(RemoteOaService.class);
        ICrmCustomerService customerService = mock(ICrmCustomerService.class);

        RenewalApprovalHandler handler = new RenewalApprovalHandler(
                renewalMapper, opportunityMapper, receivableMapper, oaService, customerService);

        CrmRenewal renewal = new CrmRenewal();
        renewal.setRenewalId(50L);
        renewal.setTenantId(100000L);
        renewal.setRenewalNo("XY202701020001");
        renewal.setRenewalName("年度续约");
        renewal.setCustomerId(100L);
        renewal.setCustomerName("星源云流");
        renewal.setRenewalAmount(new BigDecimal("50000.00"));
        renewal.setOwnerId(8L);
        renewal.setOwnerName("销售甲");
        renewal.setInstanceId("inst_1");
        when(renewalMapper.selectById(50L)).thenReturn(renewal);
        when(renewalMapper.updateStatusByInstanceId(eq(50L), eq("inst_1"), eq(CrmConstants.RenewalStatus.WON), anyString(), any()))
                .thenReturn(1);
        when(oaService.createContract(anyString(), anyString(), any())).thenReturn(R.ok(777L));

        ApprovalResultDTO dto = new ApprovalResultDTO();
        dto.setBusinessId(50L);
        dto.setProcessInstanceId("inst_1");
        handler.handleApproved(dto);

        ArgumentCaptor<CrmOpportunity> oppCaptor = ArgumentCaptor.forClass(CrmOpportunity.class);
        verify(opportunityMapper).insert(oppCaptor.capture());
        assertEquals(CrmConstants.OpportunityStage.WON, oppCaptor.getValue().getStage());
        assertEquals(CrmConstants.OpportunityStatus.CLOSED, oppCaptor.getValue().getStatus());
        verify(receivableMapper, never()).insert(any(CrmReceivable.class));
    }

    @Test
    void customerViewPushesCustomFilterIdsIntoSqlBeforePagination() {
        UserContext.setTenantId(100000L);
        UserContext.setUserId(7L);

        CrmCustomerViewMapper viewMapper = mock(CrmCustomerViewMapper.class);
        CrmCustomFieldValueService cfService = mock(CrmCustomFieldValueService.class);
        CrmCustomerViewServiceImpl service = new CrmCustomerViewServiceImpl(
                viewMapper,
                mock(ICrmCustomerService.class),
                mock(CrmSensitiveAccessService.class),
                mock(RemoteOaService.class),
                cfService,
                new ObjectMapper());

        CrmCustomFieldFilterResultVO filterResult = new CrmCustomFieldFilterResultVO();
        filterResult.setFilterApplied(Boolean.TRUE);
        filterResult.setMatchedRecordIds(List.of(101L, 102L, 103L));
        filterResult.setTotalMatched(3);
        when(cfService.filterRecordIds(eq("CUSTOMER"), any(CrmCustomFieldFilterQueryDTO.class))).thenReturn(filterResult);
        when(viewMapper.selectCustomerPage(any(), eq(100000L), eq(7L), any(CrmCustomerQueryDTO.class)))
                .thenReturn(new Page<>(1, 20, 3));
        when(viewMapper.selectFilterCounts(100000L, 7L)).thenReturn(new CrmCustomerPageVO.FilterCounts());
        when(viewMapper.selectTerritoryOptions(100000L)).thenReturn(List.of());

        CrmCustomerQueryDTO query = new CrmCustomerQueryDTO();
        query.setCustomFilterJson("{\"logic\":\"AND\",\"conditions\":[{\"fieldKey\":\"vip_tier\",\"operator\":\"EQ\",\"value\":\"S\"}]}");
        CrmCustomerPageVO result = service.queryCustomerPage(query);

        assertEquals(3L, result.getTotal());
        ArgumentCaptor<CrmCustomerQueryDTO> queryCaptor = ArgumentCaptor.forClass(CrmCustomerQueryDTO.class);
        verify(viewMapper).selectCustomerPage(any(), eq(100000L), eq(7L), queryCaptor.capture());
        assertEquals(List.of(101L, 102L, 103L), queryCaptor.getValue().getMatchedCustomerIds());
    }
}
