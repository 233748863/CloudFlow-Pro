package com.cloudflow.oa.service.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.portal.PortalIdentity;
import com.cloudflow.oa.service.remote.OaAuthReferenceClient;
import com.cloudflow.oa.service.remote.OaCrmQueryClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class OaPortalIdentityVerifierTest {

    @Test
    void returnsTrueWhenAuthPortalAndCrmContactAreBothActive() {
        OaAuthReferenceClient authClient = mock(OaAuthReferenceClient.class);
        OaCrmQueryClient crmClient = mock(OaCrmQueryClient.class);
        OaPortalIdentityVerifier verifier = new OaPortalIdentityVerifier(authClient, crmClient);

        PortalIdentity identity = new PortalIdentity(100L, 10L, 20L, 30L, 2, 5);
        OaRemoteModels.PortalIdentityVO vo = activePortalVo();
        when(authClient.getPortalIdentity(10L, 100L)).thenReturn(R.ok(vo));
        when(crmClient.verifyPortalContact(any(OaRemoteModels.PortalContactVerifyReq.class))).thenReturn(R.ok(Boolean.TRUE));

        assertTrue(verifier.isActive(identity));
        verify(crmClient).verifyPortalContact(any(OaRemoteModels.PortalContactVerifyReq.class));
    }

    @Test
    void returnsFalseWithoutCallingCrmWhenTenantExpiredOrSessionMismatch() {
        OaAuthReferenceClient authClient = mock(OaAuthReferenceClient.class);
        OaCrmQueryClient crmClient = mock(OaCrmQueryClient.class);
        OaPortalIdentityVerifier verifier = new OaPortalIdentityVerifier(authClient, crmClient);

        PortalIdentity identity = new PortalIdentity(100L, 10L, 20L, 30L, 2, 5);
        OaRemoteModels.PortalIdentityVO expired = activePortalVo();
        expired.setTenantExpireTime(LocalDateTime.now().minusMinutes(5));
        when(authClient.getPortalIdentity(10L, 100L)).thenReturn(R.ok(expired));

        assertFalse(verifier.isActive(identity));
        verify(crmClient, never()).verifyPortalContact(any(OaRemoteModels.PortalContactVerifyReq.class));
    }

    @Test
    void returnsFalseWhenCrmContactVerificationRejects() {
        OaAuthReferenceClient authClient = mock(OaAuthReferenceClient.class);
        OaCrmQueryClient crmClient = mock(OaCrmQueryClient.class);
        OaPortalIdentityVerifier verifier = new OaPortalIdentityVerifier(authClient, crmClient);

        PortalIdentity identity = new PortalIdentity(100L, 10L, 20L, 30L, 2, 5);
        when(authClient.getPortalIdentity(10L, 100L)).thenReturn(R.ok(activePortalVo()));
        when(crmClient.verifyPortalContact(any(OaRemoteModels.PortalContactVerifyReq.class))).thenReturn(R.ok(Boolean.FALSE));

        assertFalse(verifier.isActive(identity));
    }

    private static OaRemoteModels.PortalIdentityVO activePortalVo() {
        OaRemoteModels.PortalIdentityVO vo = new OaRemoteModels.PortalIdentityVO();
        vo.setPortalUserId(100L);
        vo.setTenantId(10L);
        vo.setCustomerId(20L);
        vo.setContactId(30L);
        vo.setUserType("CUSTOMER_CONTACT");
        vo.setRefBizType("CRM_CONTACT");
        vo.setSessionVersion(2L);
        vo.setStatus("ACTIVE");
        vo.setTenantStatus("0");
        vo.setTenantExpireTime(LocalDateTime.now().plusDays(30));
        return vo;
    }
}
