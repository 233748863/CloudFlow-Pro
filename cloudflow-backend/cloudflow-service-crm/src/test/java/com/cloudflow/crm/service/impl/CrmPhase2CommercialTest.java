package com.cloudflow.crm.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.pdf.HtmlToPdfSupport;
import com.cloudflow.common.statemachine.core.StateMachine;
import com.cloudflow.common.statemachine.core.StateMachineRegistry;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmActivity;
import com.cloudflow.crm.domain.CrmContact;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmLead;
import com.cloudflow.crm.domain.CrmQuote;
import com.cloudflow.crm.domain.CrmQuoteLine;
import com.cloudflow.crm.domain.CrmServiceTicket;
import com.cloudflow.crm.domain.dto.CrmDuplicateCheckRequest;
import com.cloudflow.crm.domain.dto.CrmLeadConvertDTO;
import com.cloudflow.crm.domain.vo.CrmDuplicateCheckResultVO;
import com.cloudflow.crm.domain.vo.CrmQuoteDiffVO;
import com.cloudflow.crm.domain.vo.CrmQuoteLineVO;
import com.cloudflow.crm.domain.vo.CrmQuoteVO;
import com.cloudflow.crm.enums.CrmLeadEvent;
import com.cloudflow.crm.enums.CrmLeadStatus;
import com.cloudflow.crm.mapper.CrmActivityMapper;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.mapper.CrmLeadMapper;
import com.cloudflow.crm.mapper.CrmServiceTicketMapper;
import com.cloudflow.crm.service.ICrmContactService;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.ICrmOpportunityService;
import com.cloudflow.crm.service.opportunity.CrmSalesStageService;
import com.cloudflow.crm.service.remote.CrmAuthSupportHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CrmPhase2CommercialTest {

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void duplicateCheckDetectsExactPhoneCreditCodeAndFuzzyCompanyName() {
        UserContext.setTenantId(100000L);
        CrmCustomerMapper customerMapper = mock(CrmCustomerMapper.class);
        CrmLeadMapper leadMapper = mock(CrmLeadMapper.class);
        CrmDuplicateCheckService service = new CrmDuplicateCheckService(customerMapper, leadMapper);

        CrmCustomer existing = new CrmCustomer();
        existing.setCustomerId(201L);
        existing.setCustomerCode("KH202701020001");
        existing.setCustomerName("星源云流数字科技有限公司");
        existing.setPhone("138-0013-8000");
        existing.setCreditCode("91310000MA1FL00001");
        existing.setOwnerName("张三");
        when(customerMapper.selectDuplicateCandidates(eq(100000L), any(), any(), any(), any(), any()))
                .thenReturn(List.of(existing));
        when(leadMapper.selectDuplicateCandidates(eq(100000L), any(), any(), any(), any()))
                .thenReturn(List.of());

        CrmDuplicateCheckRequest exactReq = new CrmDuplicateCheckRequest();
        exactReq.setCompanyName("星源云流数字科技");
        exactReq.setMobile("13800138000");
        CrmDuplicateCheckResultVO exactRes = service.check(exactReq);
        assertTrue(exactRes.isHasExactDuplicate());
        assertEquals(1, exactRes.getCustomerMatches().size());
        assertEquals("EXACT", exactRes.getCustomerMatches().get(0).getMatchType());
        assertTrue(exactRes.getCustomerMatches().get(0).getMatchedFields().contains("phone"));

        CrmDuplicateCheckRequest fuzzyReq = new CrmDuplicateCheckRequest();
        fuzzyReq.setCompanyName("星源云流");
        CrmDuplicateCheckResultVO fuzzyRes = service.check(fuzzyReq);
        assertFalse(fuzzyRes.isHasExactDuplicate());
        assertTrue(fuzzyRes.isHasFuzzyDuplicate());
        assertEquals("FUZZY", fuzzyRes.getCustomerMatches().get(0).getMatchType());
    }

    @Test
    @SuppressWarnings("unchecked")
    void leadConvertMergesIntoExistingCustomerWithoutDuplicateAccount() {
        UserContext.setTenantId(100000L);
        UserContext.setUserId(10L);
        UserContext.setUserName("sales_a");

        ICrmCustomerService customerService = mock(ICrmCustomerService.class);
        CrmCustomerMapper customerMapper = mock(CrmCustomerMapper.class);
        CrmLeadMapper leadMapper = mock(CrmLeadMapper.class);
        CrmActivityMapper activityMapper = mock(CrmActivityMapper.class);
        StateMachineRegistry smRegistry = mock(StateMachineRegistry.class);
        StateMachine<CrmLeadStatus, CrmLeadEvent> sm = mock(StateMachine.class);
        OutboxPublisher outbox = mock(OutboxPublisher.class);
        CrmReferenceService references = mock(CrmReferenceService.class);
        ICrmContactService contactService = mock(ICrmContactService.class);

        CrmLeadServiceImpl service = new CrmLeadServiceImpl(
                customerService,
                customerMapper,
                activityMapper,
                smRegistry,
                outbox,
                new ObjectMapper().findAndRegisterModules(),
                mock(CrmProfileService.class),
                mock(CrmLeadScoreService.class),
                mock(CrmRuleService.class),
                references,
                mock(CrmAuditTrail.class),
                contactService,
                mock(ICrmOpportunityService.class),
                mock(CrmAutoAssignmentEngine.class),
                mock(CrmSalesStageService.class));
        setField(service, "baseMapper", leadMapper);

        CrmLead lead = new CrmLead();
        lead.setLeadId(301L);
        lead.setTenantId(100000L);
        lead.setLeadNo("XS202701020001");
        lead.setLeadName("增购需求");
        lead.setContactName("李经理");
        lead.setMobile("13900001111");
        lead.setOwnerId(10L);
        lead.setOwnerName("sales_a");
        lead.setStatus(CrmConstants.LeadStatus.QUALIFIED);
        lead.setDeleted(0);
        when(leadMapper.lockById(301L)).thenReturn(lead);
        when(leadMapper.updateById(any(CrmLead.class))).thenReturn(1);
        when(smRegistry.<CrmLeadStatus, CrmLeadEvent>require("CrmLead")).thenReturn(sm);
        when(sm.fire(CrmLeadStatus.QUALIFIED, CrmLeadEvent.CONVERT)).thenReturn(CrmLeadStatus.CONVERTED);

        CrmCustomer existing = new CrmCustomer();
        existing.setCustomerId(888L);
        existing.setCustomerName("老客户科技");
        existing.setOwnerId(10L);
        existing.setOwnerName("sales_a");
        existing.setDeleted(0);
        when(customerService.getAccessibleCustomer(888L)).thenReturn(existing);
        when(contactService.createContact(any(CrmContact.class))).thenReturn(true);

        CrmLeadConvertDTO dto = new CrmLeadConvertDTO();
        dto.setLeadId(301L);
        dto.setExistingCustomerId(888L);
        Long customerId = service.convertLead(dto);

        assertEquals(888L, customerId);
        verify(customerService, never()).createCustomer(any(CrmCustomer.class));
        verify(activityMapper).migrateLeadActivitiesToCustomer(
                eq(100000L), eq(301L), eq(888L), eq("老客户科技"), any(), eq("sales_a"));
    }

    @Test
    void quoteDiffTieredDiscountAndPdfRenderingWorkEndToEnd() throws Exception {
        assertEquals(new BigDecimal("100"), CrmQuoteServiceImpl.resolveTieredVolumeDiscount(new BigDecimal("10")));
        assertEquals(new BigDecimal("95"), CrmQuoteServiceImpl.resolveTieredVolumeDiscount(new BigDecimal("50")));
        assertEquals(new BigDecimal("90"), CrmQuoteServiceImpl.resolveTieredVolumeDiscount(new BigDecimal("120")));

        CrmQuote q1 = new CrmQuote();
        q1.setQuoteId(1L);
        q1.setQuoteNo("BJ202701020001");
        q1.setRevisionNo(1);
        q1.setTotalAmount(new BigDecimal("10000.00"));
        q1.setTaxAmount(new BigDecimal("600.00"));

        CrmQuoteLine q1Line1 = new CrmQuoteLine();
        q1Line1.setProductId(10L);
        q1Line1.setProductName("CloudFlow 企业版年费");
        q1Line1.setQuantity(new BigDecimal("10"));
        q1Line1.setUnitPrice(new BigDecimal("1000.00"));
        q1Line1.setDiscountRate(new BigDecimal("100"));
        q1Line1.setLineAmount(new BigDecimal("10000.00"));

        CrmQuote q2 = new CrmQuote();
        q2.setQuoteId(2L);
        q2.setQuoteNo("BJ202701020001-V2");
        q2.setRevisionNo(2);
        q2.setTotalAmount(new BigDecimal("14000.00"));
        q2.setTaxAmount(new BigDecimal("840.00"));

        CrmQuoteLine q2Line1 = new CrmQuoteLine();
        q2Line1.setProductId(10L);
        q2Line1.setProductName("CloudFlow 企业版年费");
        q2Line1.setQuantity(new BigDecimal("12"));
        q2Line1.setUnitPrice(new BigDecimal("1000.00"));
        q2Line1.setDiscountRate(new BigDecimal("100"));
        q2Line1.setLineAmount(new BigDecimal("12000.00"));

        CrmQuoteLine q2Line2 = new CrmQuoteLine();
        q2Line2.setProductId(20L);
        q2Line2.setProductName("实施服务包");
        q2Line2.setQuantity(new BigDecimal("1"));
        q2Line2.setUnitPrice(new BigDecimal("2000.00"));
        q2Line2.setDiscountRate(new BigDecimal("100"));
        q2Line2.setLineAmount(new BigDecimal("2000.00"));

        CrmQuoteDiffVO diff = CrmQuoteServiceImpl.buildQuoteDiff(q1, List.of(q1Line1), q2, List.of(q2Line1, q2Line2));
        assertEquals(new BigDecimal("4000.00"), diff.getAmountDelta());
        assertEquals(2, diff.getLineDiffs().size());
        assertEquals("MODIFIED", diff.getLineDiffs().get(0).getChangeType());
        assertEquals("ADDED", diff.getLineDiffs().get(1).getChangeType());

        CrmQuoteVO vo = new CrmQuoteVO();
        vo.setQuoteNo("BJ202701020001-V2");
        vo.setRevisionNo(2);
        vo.setQuoteName("Enterprise Subscription");
        vo.setCustomerName("Acme Corp");
        vo.setCurrency("CNY");
        vo.setValidUntil(LocalDate.of(2027, 2, 2));
        vo.setTaxAmount(new BigDecimal("840.00"));
        vo.setTotalAmount(new BigDecimal("14000.00"));
        CrmQuoteLineVO lineVo = new CrmQuoteLineVO();
        lineVo.setProductName("CloudFlow Enterprise");
        lineVo.setSpec("Annual");
        lineVo.setQuantity(new BigDecimal("12"));
        lineVo.setUnitPrice(new BigDecimal("1000.00"));
        lineVo.setDiscountRate(new BigDecimal("100"));
        lineVo.setLineAmount(new BigDecimal("12000.00"));
        vo.setLines(List.of(lineVo));

        byte[] pdfBytes = HtmlToPdfSupport.render(CrmQuoteServiceImpl.buildQuoteHtml(vo), null);
        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 500);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII));
    }

    @Test
    void ticketInternalNotesAndCsatFollowIsolationAndValidationRules() {
        UserContext.setTenantId(100000L);
        UserContext.setUserId(20L);
        UserContext.setUserName("support_1");

        CrmServiceTicketMapper ticketMapper = mock(CrmServiceTicketMapper.class);
        CrmActivityMapper activityMapper = mock(CrmActivityMapper.class);
        ICrmCustomerService customerService = mock(ICrmCustomerService.class);
        CrmSlaService slaService = mock(CrmSlaService.class);

        CrmServiceTicketServiceImpl service = new CrmServiceTicketServiceImpl(
                customerService,
                slaService,
                mock(CrmReferenceService.class),
                mock(CrmAuthSupportHelper.class),
                mock(CrmAuditTrail.class),
                activityMapper);
        setField(service, "baseMapper", ticketMapper);

        CrmServiceTicket ticket = new CrmServiceTicket();
        ticket.setTicketId(600L);
        ticket.setTenantId(100000L);
        ticket.setCustomerId(100L);
        ticket.setCustomerName("星源云流");
        ticket.setTicketNo("GD202701020001");
        ticket.setOwnerId(20L);
        ticket.setOwnerName("support_1");
        ticket.setSeverity("P2");
        ticket.setStatus("OPEN");
        ticket.setDeleted(0);
        when(ticketMapper.lockById(600L)).thenReturn(ticket);
        when(ticketMapper.selectByIdWithDataScope(eq(600L), any())).thenReturn(ticket);
        when(activityMapper.insert(any(CrmActivity.class))).thenReturn(1);
        when(ticketMapper.updateById(any(CrmServiceTicket.class))).thenReturn(1);

        CrmActivity internalNote = service.addTicketNote(600L, "研发内部排查：数据库索引需优化", true);
        assertEquals(1, internalNote.getInternalOnly());
        verify(slaService, never()).change(any(), any(), any(), eq(true));

        assertThrows(IllegalArgumentException.class, () -> service.recordCsat(600L, 5, "未解决不能评价"));

        ticket.setStatus("RESOLVED");
        assertThrows(IllegalArgumentException.class, () -> service.recordCsat(600L, 6, "超分"));
        CrmServiceTicket rated = service.recordCsat(600L, 5, "响应迅速，问题彻底解决");
        assertEquals(5, rated.getCsatScore());
        assertNotNull(rated.getCsatTime());
        verify(customerService).refreshHealth(100L);
    }

    private static void setField(Object target, String fieldName, Object value) {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            } catch (IllegalAccessException ex) {
                throw new IllegalStateException(ex);
            }
        }
        throw new IllegalArgumentException("Field not found: " + fieldName);
    }
}
