package com.cloudflow.crm.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.sensitive.config.SensitiveBeanSerializerModifier;
import com.cloudflow.common.sensitive.context.SensitiveContext;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.crm.domain.CrmContact;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmLead;
import com.cloudflow.crm.domain.vo.CrmContactSensitiveVO;
import com.cloudflow.crm.domain.vo.CrmCustomerSensitiveVO;
import com.cloudflow.crm.domain.vo.CrmLeadSensitiveVO;
import com.cloudflow.crm.service.ICrmContactService;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CrmSensitiveAccessServiceTest {

    private ICrmCustomerService customerService;
    private ICrmContactService contactService;
    private CrmReferenceService referenceService;
    private CrmAuditTrail auditTrail;
    private CrmSensitiveAccessService sensitiveAccessService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        customerService = mock(ICrmCustomerService.class);
        contactService = mock(ICrmContactService.class);
        referenceService = mock(CrmReferenceService.class);
        auditTrail = mock(CrmAuditTrail.class);
        sensitiveAccessService = new CrmSensitiveAccessService(
            customerService, contactService, referenceService, auditTrail
        );

        objectMapper = new ObjectMapper();
        SimpleModule module = new SimpleModule("crm-sensitive-test");
        module.setSerializerModifier(new SensitiveBeanSerializerModifier());
        objectMapper.registerModule(module);

        TenantContext.setTenantId(100000L);
        UserContext.setTenantId(100000L);
    }

    @AfterEach
    void tearDown() {
        SensitiveContext.clear();
        UserContext.clear();
        TenantContext.clear();
    }

    @Test
    void adminCanRevealCustomerPlaintextAndWritesHighRiskAudit() throws Exception {
        UserContext.setUserId(1L);
        UserContext.setUserName("admin");
        UserContext.setRoles(Set.of("admin"));
        UserContext.setPermissions(Set.of("crm:customer:list"));

        CrmCustomer customer = sampleCustomer(1001L, 99L);
        when(customerService.getAccessibleCustomer(1001L)).thenReturn(customer);

        CrmCustomerSensitiveVO vo = sensitiveAccessService.revealCustomerSensitive(1001L, "VIEW");

        assertTrue(SensitiveContext.isPlaintextAllowed());
        verify(auditTrail).record(
            "查看CRM客户敏感明文",
            "CRM_CUSTOMER:1001",
            "场景=VIEW;字段=phone,email,address,creditCode",
            true
        );

        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(vo));
        assertEquals("13912344515", json.get("phone").asText());
        assertEquals("biz@zhongtai.cn", json.get("email").asText());
        assertEquals("浦东大道", json.get("address").asText());
        assertEquals("91310000123456789X", json.get("creditCode").asText());
    }

    @Test
    void customerOwnerWithEditPermissionCanRevealForEditScene() {
        UserContext.setUserId(88L);
        UserContext.setUserName("sales_li");
        UserContext.setRoles(Set.of("sales_rep"));
        UserContext.setPermissions(Set.of("crm:customer:list", "crm:customer:edit"));

        CrmCustomer customer = sampleCustomer(1002L, 88L);
        when(customerService.getAccessibleCustomer(1002L)).thenReturn(customer);

        CrmCustomerSensitiveVO vo = sensitiveAccessService.revealCustomerSensitive(1002L, "edit");

        assertEquals("13912344515", vo.getPhone());
        assertTrue(SensitiveContext.isPlaintextAllowed());
        verify(auditTrail).record(
            "查看CRM客户敏感明文",
            "CRM_CUSTOMER:1002",
            "场景=EDIT;字段=phone,email,address,creditCode",
            true
        );
    }

    @Test
    void unauthorizedEmployeeIsRejectedAndDeniedAttemptIsAudited() {
        UserContext.setUserId(77L);
        UserContext.setUserName("viewer_wang");
        UserContext.setRoles(Set.of("employee"));
        UserContext.setPermissions(Set.of("crm:customer:list"));

        CrmCustomer customer = sampleCustomer(1003L, 88L);
        when(customerService.getAccessibleCustomer(1003L)).thenReturn(customer);

        ServiceException ex = assertThrows(
            ServiceException.class,
            () -> sensitiveAccessService.revealCustomerSensitive(1003L, "VIEW")
        );

        assertEquals(403, ex.getCode());
        assertFalse(SensitiveContext.isPlaintextAllowed());
        verify(auditTrail).recordAttempt(
            "查看CRM客户敏感明文(拒绝)",
            "CRM_CUSTOMER:1003",
            "场景=VIEW;原因=角色或权限不足",
            true
        );
        verify(auditTrail, never()).record(
            "查看CRM客户敏感明文",
            "CRM_CUSTOMER:1003",
            "场景=VIEW;字段=phone,email,address,creditCode",
            true
        );
    }

    @Test
    void authorizedUserCanRevealContactPlaintextWithParentCustomerDataScope() throws Exception {
        UserContext.setUserId(1L);
        UserContext.setUserName("admin");
        UserContext.setRoles(Set.of("admin"));
        UserContext.setPermissions(Set.of("crm:contact:list"));

        CrmContact contact = new CrmContact();
        contact.setContactId(2001L);
        contact.setTenantId(100000L);
        contact.setCustomerId(1001L);
        contact.setDeleted(0);
        contact.setMobile("13912344515");
        contact.setPhone("021-88886666");
        contact.setEmail("u1@zhongtai.cn");
        contact.setVersion(3);

        CrmCustomer customer = sampleCustomer(1001L, 99L);
        when(contactService.getById(2001L)).thenReturn(contact);
        when(customerService.getAccessibleCustomer(1001L)).thenReturn(customer);

        CrmContactSensitiveVO vo = sensitiveAccessService.revealContactSensitive(2001L, "VIEW");

        assertTrue(SensitiveContext.isPlaintextAllowed());
        verify(auditTrail).record(
            "查看CRM联系人敏感明文",
            "CRM_CONTACT:2001",
            "客户=1001;场景=VIEW;字段=mobile,phone,email",
            true
        );

        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(vo));
        assertEquals("13912344515", json.get("mobile").asText());
        assertEquals("021-88886666", json.get("phone").asText());
        assertEquals("u1@zhongtai.cn", json.get("email").asText());
        assertEquals(3, json.get("version").asInt());
    }

    @Test
    void authorizedUserCanRevealLeadPlaintextAndUnauthorizedIsRejected() throws Exception {
        UserContext.setUserId(1L);
        UserContext.setUserName("admin");
        UserContext.setRoles(Set.of("admin"));
        UserContext.setPermissions(Set.of("crm:lead:list"));

        CrmLead lead = new CrmLead();
        lead.setLeadId(3001L);
        lead.setTenantId(100000L);
        lead.setOwnerId(55L);
        lead.setPhone("13912344515");
        lead.setEmail("lead@zhongtai.cn");
        lead.setVersion(1);
        when(referenceService.lead(3001L)).thenReturn(lead);

        CrmLeadSensitiveVO vo = sensitiveAccessService.revealLeadSensitive(3001L, "VIEW");
        assertTrue(SensitiveContext.isPlaintextAllowed());
        verify(auditTrail).record(
            "查看CRM线索敏感明文",
            "CRM_LEAD:3001",
            "场景=VIEW;字段=mobile,phone,email",
            true
        );
        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(vo));
        assertEquals("13912344515", json.get("phone").asText());
        assertEquals("lead@zhongtai.cn", json.get("email").asText());

        SensitiveContext.clear();
        UserContext.setUserId(77L);
        UserContext.setRoles(Set.of("employee"));
        UserContext.setPermissions(Set.of("crm:lead:list"));
        ServiceException ex = assertThrows(
            ServiceException.class,
            () -> sensitiveAccessService.revealLeadSensitive(3001L, "VIEW")
        );
        assertEquals(403, ex.getCode());
        assertFalse(SensitiveContext.isPlaintextAllowed());
    }

    private CrmCustomer sampleCustomer(Long customerId, Long ownerId) {
        CrmCustomer customer = new CrmCustomer();
        customer.setCustomerId(customerId);
        customer.setTenantId(100000L);
        customer.setOwnerId(ownerId);
        customer.setPhone("13912344515");
        customer.setEmail("biz@zhongtai.cn");
        customer.setAddress("浦东大道");
        customer.setCreditCode("91310000123456789X");
        customer.setVersion(2);
        customer.setDeleted(0);
        return customer;
    }
}
