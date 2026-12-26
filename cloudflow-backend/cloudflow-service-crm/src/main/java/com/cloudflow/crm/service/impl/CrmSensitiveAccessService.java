package com.cloudflow.crm.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.sensitive.context.SensitiveContext;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmContact;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmLead;
import com.cloudflow.crm.domain.vo.CrmContactSensitiveVO;
import com.cloudflow.crm.domain.vo.CrmCustomerSensitiveVO;
import com.cloudflow.crm.domain.vo.CrmLeadSensitiveVO;
import com.cloudflow.crm.service.ICrmContactService;
import com.cloudflow.crm.service.ICrmCustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * CRM 敏感信息受控解敏服务。
 * <p>
 * 默认所有列表与详情接口保持脱敏；仅允许授权角色或具备显式解敏权限/编辑权限的客户负责人在
 * 通过数据范围校验并写入高风险审计日志后，按单条记录按需查看明文（或编辑前加载明文防星号覆盖）。
 */
@Service
@RequiredArgsConstructor
public class CrmSensitiveAccessService {

    private static final Set<String> UNMASK_ROLES = Set.of(
        "admin", "super_admin", "sales_manager", "customer_success"
    );
    private static final String PERM_CUSTOMER_UNMASK = "crm:customer:unmask";
    private static final String PERM_CONTACT_UNMASK = "crm:contact:unmask";
    private static final String PERM_LEAD_UNMASK = "crm:lead:unmask";
    private static final String PERM_CUSTOMER_EDIT = "crm:customer:edit";
    private static final String PERM_CONTACT_EDIT = "crm:contact:edit";
    private static final String PERM_LEAD_EDIT = "crm:lead:edit";

    private final ICrmCustomerService crmCustomerService;
    private final ICrmContactService crmContactService;
    private final CrmReferenceService crmReferenceService;
    private final CrmAuditTrail auditTrail;

    public boolean canRevealCustomer(Long ownerId) {
        return canReveal(ownerId, PERM_CUSTOMER_UNMASK, PERM_CUSTOMER_EDIT);
    }

    public boolean canRevealContact(Long customerOwnerId) {
        return canReveal(customerOwnerId, PERM_CONTACT_UNMASK, PERM_CONTACT_EDIT);
    }

    public boolean canRevealLead(Long ownerId) {
        return canReveal(ownerId, PERM_LEAD_UNMASK, PERM_LEAD_EDIT);
    }

    public CrmCustomerSensitiveVO revealCustomerSensitive(Long customerId, String scene) {
        if (customerId == null) {
            throw new IllegalArgumentException("客户ID不能为空");
        }
        String normalizedScene = normalizeScene(scene);
        CrmCustomer customer = crmCustomerService.getAccessibleCustomer(customerId);
        if (!canRevealCustomer(customer.getOwnerId())) {
            auditTrail.recordAttempt(
                "查看CRM客户敏感明文(拒绝)",
                "CRM_CUSTOMER:" + customerId,
                "场景=" + normalizedScene + ";原因=角色或权限不足",
                true
            );
            throw new ServiceException("无权查看客户敏感信息明文", ErrorCodeConstants.FORBIDDEN);
        }
        auditTrail.record(
            "查看CRM客户敏感明文",
            "CRM_CUSTOMER:" + customerId,
            "场景=" + normalizedScene + ";字段=phone,email,address,creditCode",
            true
        );
        SensitiveContext.allowPlaintextForCurrentRequest();

        CrmCustomerSensitiveVO vo = new CrmCustomerSensitiveVO();
        vo.setCustomerId(customer.getCustomerId());
        vo.setPhone(customer.getPhone());
        vo.setEmail(customer.getEmail());
        vo.setAddress(customer.getAddress());
        vo.setCreditCode(customer.getCreditCode());
        vo.setVersion(customer.getVersion());
        return vo;
    }

    public CrmContactSensitiveVO revealContactSensitive(Long contactId, String scene) {
        if (contactId == null) {
            throw new IllegalArgumentException("联系人ID不能为空");
        }
        String normalizedScene = normalizeScene(scene);
        CrmContact contact = crmContactService.getById(contactId);
        Long tenantId = CrmRecordSupport.tenantId();
        if (contact == null
                || !CrmConstants.DelFlag.NORMAL.equals(contact.getDeleted())
                || !Objects.equals(tenantId, contact.getTenantId())) {
            throw new ServiceException("联系人不存在或无权访问", ErrorCodeConstants.NOT_FOUND);
        }
        CrmCustomer customer = crmCustomerService.getAccessibleCustomer(contact.getCustomerId());
        if (!canRevealContact(customer.getOwnerId())) {
            auditTrail.recordAttempt(
                "查看CRM联系人敏感明文(拒绝)",
                "CRM_CONTACT:" + contactId,
                "客户=" + contact.getCustomerId() + ";场景=" + normalizedScene + ";原因=角色或权限不足",
                true
            );
            throw new ServiceException("无权查看联系人敏感信息明文", ErrorCodeConstants.FORBIDDEN);
        }
        auditTrail.record(
            "查看CRM联系人敏感明文",
            "CRM_CONTACT:" + contactId,
            "客户=" + contact.getCustomerId() + ";场景=" + normalizedScene + ";字段=mobile,phone,email",
            true
        );
        SensitiveContext.allowPlaintextForCurrentRequest();

        CrmContactSensitiveVO vo = new CrmContactSensitiveVO();
        vo.setContactId(contact.getContactId());
        vo.setCustomerId(contact.getCustomerId());
        vo.setMobile(contact.getMobile());
        vo.setPhone(contact.getPhone());
        vo.setEmail(contact.getEmail());
        vo.setVersion(contact.getVersion());
        return vo;
    }

    public CrmLeadSensitiveVO revealLeadSensitive(Long leadId, String scene) {
        if (leadId == null) {
            throw new IllegalArgumentException("线索ID不能为空");
        }
        String normalizedScene = normalizeScene(scene);
        CrmLead lead = crmReferenceService.lead(leadId);
        if (!canRevealLead(lead.getOwnerId())) {
            auditTrail.recordAttempt(
                "查看CRM线索敏感明文(拒绝)",
                "CRM_LEAD:" + leadId,
                "场景=" + normalizedScene + ";原因=角色或权限不足",
                true
            );
            throw new ServiceException("无权查看线索敏感信息明文", ErrorCodeConstants.FORBIDDEN);
        }
        auditTrail.record(
            "查看CRM线索敏感明文",
            "CRM_LEAD:" + leadId,
            "场景=" + normalizedScene + ";字段=mobile,phone,email",
            true
        );
        SensitiveContext.allowPlaintextForCurrentRequest();

        CrmLeadSensitiveVO vo = new CrmLeadSensitiveVO();
        vo.setLeadId(lead.getLeadId());
        vo.setMobile(lead.getMobile());
        vo.setPhone(lead.getPhone());
        vo.setEmail(lead.getEmail());
        vo.setVersion(lead.getVersion());
        return vo;
    }

    private boolean canReveal(Long ownerId, String unmaskPermission, String editPermission) {
        Set<String> permissions = UserContext.getPermissions();
        if (permissions != null) {
            if (permissions.contains("*:*:*")
                    || permissions.contains("*:*")
                    || permissions.contains("*")
                    || permissions.contains(unmaskPermission)) {
                return true;
            }
        }
        Set<String> roles = UserContext.getRoles();
        if (roles != null) {
            for (String role : roles) {
                if (StringUtils.hasText(role) && UNMASK_ROLES.contains(role.trim().toLowerCase(Locale.ROOT))) {
                    return true;
                }
            }
        }
        Long currentUserId = UserContext.getUserId();
        if (currentUserId != null && ownerId != null && currentUserId.equals(ownerId)) {
            return permissions != null && permissions.contains(editPermission);
        }
        return false;
    }

    private String normalizeScene(String scene) {
        if (StringUtils.hasText(scene) && "EDIT".equalsIgnoreCase(scene.trim())) {
            return "EDIT";
        }
        return "VIEW";
    }
}
