package com.cloudflow.crm.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.crm.domain.CrmActivity;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmFieldCheckin;
import com.cloudflow.crm.mapper.CrmActivityMapper;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.mapper.CrmFieldCheckinMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CrmPhase3FieldCheckinTest {

    @AfterEach
    void cleanup() {
        UserContext.clear();
    }

    @Test
    void fieldCheckinComputesGeofenceDistanceAndWritesStructuredTimelineActivity() {
        UserContext.setTenantId(100000L);
        UserContext.setUserId(7L);
        UserContext.setUserName("sales7");

        CrmFieldCheckinMapper checkinMapper = mock(CrmFieldCheckinMapper.class);
        CrmCustomerMapper customerMapper = mock(CrmCustomerMapper.class);
        CrmActivityMapper activityMapper = mock(CrmActivityMapper.class);

        CrmCustomer customer = new CrmCustomer();
        customer.setCustomerId(88L);
        customer.setTenantId(100000L);
        customer.setCustomerName("上海张江智能制造");
        customer.setDeleted(0);
        when(customerMapper.selectById(88L)).thenReturn(customer);
        when(checkinMapper.insertCheckin(any(CrmFieldCheckin.class))).thenAnswer(inv -> {
            ((CrmFieldCheckin) inv.getArgument(0)).setCheckinId(501L);
            return 1;
        });

        CrmFieldCheckinService service = new CrmFieldCheckinService(checkinMapper, customerMapper, activityMapper);

        // 距离目标约 0 米 -> 围栏有效
        CrmFieldCheckinService.FieldCheckinVO near = service.createCheckin(
                new CrmFieldCheckinService.FieldCheckinCreateRequest(
                        88L, null, "ONSITE_DEMO",
                        new BigDecimal("31.205100"), new BigDecimal("121.602200"),
                        new BigDecimal("31.205100"), new BigDecimal("121.602200"),
                        "上海市浦东新区张江高科", null, "现场演示完成", "下周发送正式报价"));
        assertTrue(near.geofenceValid());
        assertEquals(0, near.distanceMeters());
        verify(activityMapper).insert(any(CrmActivity.class));

        // 距离超过 500 米 -> 标记围栏偏离
        int farDist = CrmFieldCheckinService.haversineMeters(31.2051, 121.6022, 31.2200, 121.6022);
        assertTrue(farDist > 1500);
        CrmFieldCheckinService.FieldCheckinVO far = service.createCheckin(
                new CrmFieldCheckinService.FieldCheckinCreateRequest(
                        88L, null, "ROUTINE",
                        new BigDecimal("31.205100"), new BigDecimal("121.602200"),
                        new BigDecimal("31.220000"), new BigDecimal("121.602200"),
                        "偏离点", null, "外勤走访", "电话复访"));
        assertFalse(far.geofenceValid());
    }
}
