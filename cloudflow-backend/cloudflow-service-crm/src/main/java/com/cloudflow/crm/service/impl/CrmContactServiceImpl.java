package com.cloudflow.crm.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.sensitive.enums.SensitiveType;
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.cloudflow.crm.domain.CrmContact;
import com.cloudflow.crm.mapper.CrmContactMapper;
import com.cloudflow.crm.service.ICrmContactService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class CrmContactServiceImpl extends CrmServiceSupport<CrmContactMapper, CrmContact>
        implements ICrmContactService {

    @Override
    public PageResult<CrmContact> queryPage(CrmContact query, PageQuery pageQuery) {
        return PageResult.build(baseMapper.selectPageByDataScope(pageQuery.build(), query,
                DataScopeUtils.listScope("scope_dept_id", "scope_owner_id")));
    }

    @Override
    public boolean createContact(CrmContact contact) {
        validate(contact);
        Localize.fillCommonAudit(contact, currentTenantId(), currentUserName(), now());
        return save(contact);
    }

    @Override
    @Audit(name = "更新联系人")
    public boolean updateContact(CrmContact contact) {
        if (contact == null || contact.getContactId() == null) {
            throw new IllegalArgumentException("联系人ID不能为空");
        }
        validate(contact);
        CrmContact persisted = requireById(contact.getContactId(), "联系人不存在");
        preserveContactSensitiveAndOmittedFields(contact, persisted);
        contact.setTenantId(persisted.getTenantId());
        contact.setUpdateBy(currentUserName());
        contact.setUpdateTime(now());
        return updateById(contact);
    }

    void preserveContactSensitiveAndOmittedFields(CrmContact contact, CrmContact persisted) {
        contact.setMobile(contact.getMobile() == null
            ? persisted.getMobile()
            : SensitiveUtils.preserveIfMasked(contact.getMobile(), persisted.getMobile(), SensitiveType.PHONE));
        contact.setPhone(contact.getPhone() == null
            ? persisted.getPhone()
            : SensitiveUtils.preserveIfMasked(contact.getPhone(), persisted.getPhone(), SensitiveType.PHONE));
        contact.setEmail(contact.getEmail() == null
            ? persisted.getEmail()
            : SensitiveUtils.preserveIfMasked(contact.getEmail(), persisted.getEmail(), SensitiveType.EMAIL));
        if (contact.getGender() == null) {
            contact.setGender(persisted.getGender());
        }
        if (contact.getPosition() == null) {
            contact.setPosition(persisted.getPosition());
        }
        if (contact.getDepartment() == null) {
            contact.setDepartment(persisted.getDepartment());
        }
        if (contact.getPrimaryFlag() == null) {
            contact.setPrimaryFlag(persisted.getPrimaryFlag());
        }
        if (contact.getWechat() == null) {
            contact.setWechat(persisted.getWechat());
        }
        if (contact.getQq() == null) {
            contact.setQq(persisted.getQq());
        }
        if (contact.getBirthday() == null) {
            contact.setBirthday(persisted.getBirthday());
        }
        if (contact.getRemark() == null) {
            contact.setRemark(persisted.getRemark());
        }
        if (contact.getVersion() == null) {
            contact.setVersion(persisted.getVersion());
        }
    }

    private void validate(CrmContact contact) {
        if (contact == null) {
            throw new IllegalArgumentException("联系人不能为空");
        }
        if (contact.getCustomerId() == null) {
            throw new IllegalArgumentException("客户ID不能为空");
        }
        if (!StringUtils.hasText(contact.getContactName())) {
            throw new IllegalArgumentException("联系人姓名不能为空");
        }
        if (!StringUtils.hasText(contact.getStatus())) {
            contact.setStatus("ACTIVE");
        }
    }
}
