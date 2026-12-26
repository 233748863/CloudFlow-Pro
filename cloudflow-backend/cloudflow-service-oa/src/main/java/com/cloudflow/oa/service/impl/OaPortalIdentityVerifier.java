package com.cloudflow.oa.service.impl;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.portal.PortalIdentity;
import com.cloudflow.oa.service.remote.OaAuthReferenceClient;
import com.cloudflow.oa.service.remote.OaCrmQueryClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 门户身份活跃态校验服务（通过 auth 与 crm 内部接口联合核验，替代跨库直查 sys_portal_user/sys_tenant/crm_contact/crm_customer）。
 */
@Service
@RequiredArgsConstructor
public class OaPortalIdentityVerifier {

    private final OaAuthReferenceClient authReferenceClient;
    private final OaCrmQueryClient crmQueryClient;

    public boolean isActive(PortalIdentity identity) {
        if (identity == null) {
            return false;
        }
        R<OaRemoteModels.PortalIdentityVO> authRes =
                authReferenceClient.getPortalIdentity(identity.tenantId(), identity.portalUserId());
        OaRemoteModels.PortalIdentityVO portal = authRes != null && authRes.isSuccess() ? authRes.getData() : null;
        if (portal == null) {
            return false;
        }
        if (!Objects.equals(portal.getTenantId(), identity.tenantId())
                || !Objects.equals(portal.getCustomerId(), identity.customerId())
                || !Objects.equals(portal.getContactId(), identity.contactId())
                || !"CUSTOMER_CONTACT".equals(portal.getUserType())
                || !"CRM_CONTACT".equals(portal.getRefBizType())
                || !"ACTIVE".equals(portal.getStatus())
                || portal.getSessionVersion() == null
                || portal.getSessionVersion().intValue() != identity.sessionVersion()
                || !"0".equals(portal.getTenantStatus())
                || (portal.getTenantExpireTime() != null && !portal.getTenantExpireTime().isAfter(LocalDateTime.now()))) {
            return false;
        }
        OaRemoteModels.PortalContactVerifyReq verifyReq = new OaRemoteModels.PortalContactVerifyReq();
        verifyReq.setTenantId(identity.tenantId());
        verifyReq.setCustomerId(identity.customerId());
        verifyReq.setContactId(identity.contactId());
        verifyReq.setContactVersion(identity.contactVersion());
        R<Boolean> crmRes = crmQueryClient.verifyPortalContact(verifyReq);
        return crmRes != null && crmRes.isSuccess() && Boolean.TRUE.equals(crmRes.getData());
    }
}
