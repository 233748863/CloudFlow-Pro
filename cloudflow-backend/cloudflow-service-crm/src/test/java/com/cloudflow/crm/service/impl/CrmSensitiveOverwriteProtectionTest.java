package com.cloudflow.crm.service.impl;

import com.cloudflow.common.sensitive.enums.SensitiveType;
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.cloudflow.crm.domain.CrmContact;
import com.cloudflow.crm.domain.CrmCustomer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CrmSensitiveOverwriteProtectionTest {

    @Test
    void customerUpdatePreservesOriginalPlaintextAndOmittedFields() {
        CrmCustomerServiceImpl service = new CrmCustomerServiceImpl(
            null, null, null, null, null, null, null, null, null, null, null
        );
        CrmCustomer persisted = new CrmCustomer();
        persisted.setCustomerId(100L);
        persisted.setPhone("13912344515");
        persisted.setEmail("biz@zhongtai.cn");
        persisted.setAddress("浦东大道");
        persisted.setCreditCode("91310000123456789X");
        persisted.setCustomerType("ENTERPRISE");
        persisted.setSource("CHANNEL");

        CrmCustomer incoming = new CrmCustomer();
        incoming.setCustomerId(100L);
        incoming.setPhone(SensitiveUtils.maskPhone("13912344515"));
        incoming.setEmail(null);
        incoming.setAddress(SensitiveUtils.maskAddress("浦东大道"));
        incoming.setCreditCode(SensitiveUtils.maskDefault("91310000123456789X"));

        service.preserveCustomerSensitiveAndOmittedFields(incoming, persisted);

        assertEquals("13912344515", incoming.getPhone());
        assertEquals("biz@zhongtai.cn", incoming.getEmail());
        assertEquals("浦东大道", incoming.getAddress());
        assertEquals("91310000123456789X", incoming.getCreditCode());
        assertEquals("ENTERPRISE", incoming.getCustomerType());
        assertEquals("CHANNEL", incoming.getSource());
    }

    @Test
    void contactUpdatePreservesOriginalPlaintextWhenMaskedValuesOrNullsSubmitted() {
        CrmContactServiceImpl service = new CrmContactServiceImpl();
        CrmContact persisted = new CrmContact();
        persisted.setContactId(10L);
        persisted.setMobile("13912344515");
        persisted.setPhone("021-55667788");
        persisted.setEmail("user@zhongtai.cn");
        persisted.setPosition("总监");
        persisted.setVersion(4);

        CrmContact incoming = new CrmContact();
        incoming.setContactId(10L);
        incoming.setMobile(SensitiveUtils.maskPhone("13912344515"));
        incoming.setPhone(null);
        incoming.setEmail(SensitiveUtils.maskEmail("user@zhongtai.cn"));
        incoming.setPosition("副总裁");

        service.preserveContactSensitiveAndOmittedFields(incoming, persisted);

        assertEquals("13912344515", incoming.getMobile());
        assertEquals("021-55667788", incoming.getPhone());
        assertEquals("user@zhongtai.cn", incoming.getEmail());
        assertEquals("副总裁", incoming.getPosition());
        assertEquals(4, incoming.getVersion());
    }

    @Test
    void contactUpdateAcceptsExplicitNewPlaintextValues() {
        CrmContactServiceImpl service = new CrmContactServiceImpl();
        CrmContact persisted = new CrmContact();
        persisted.setMobile("13912344515");
        persisted.setEmail("user@zhongtai.cn");

        CrmContact incoming = new CrmContact();
        incoming.setMobile("13800009999");
        incoming.setEmail("new.contact@zhongtai.cn");

        service.preserveContactSensitiveAndOmittedFields(incoming, persisted);

        assertEquals("13800009999", incoming.getMobile());
        assertEquals("new.contact@zhongtai.cn", incoming.getEmail());
        assertEquals("13800009999",
            SensitiveUtils.preserveIfMasked("13800009999", "13912344515", SensitiveType.PHONE));
    }
}
