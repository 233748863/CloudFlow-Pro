package com.cloudflow.oa.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.oa.domain.vo.OaIdentityReference;
import com.cloudflow.oa.domain.vo.ScheduleEventVO;
import com.cloudflow.oa.mapper.OaIdentityReferenceMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OaScheduleAttendeeEnricherTest {

    private OaIdentityReferenceMapper identityMapper;
    private OaScheduleAttendeeEnricher enricher;

    @BeforeEach
    void setUp() {
        identityMapper = mock(OaIdentityReferenceMapper.class);
        enricher = new OaScheduleAttendeeEnricher(identityMapper, new ObjectMapper());
        TenantContext.setTenantId(100000L);
        UserContext.setTenantId(100000L);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        UserContext.clear();
    }

    @Test
    void enrichResolvesJsonArrayAttendeeIdsToRealNamesInSingleBatch() {
        ScheduleEventVO e1 = new ScheduleEventVO();
        e1.setEventId(1L);
        e1.setAttendees("[33645001, 33645006, 33645007]");

        ScheduleEventVO e2 = new ScheduleEventVO();
        e2.setEventId(2L);
        e2.setAttendees("33645006, 33645007");

        OaIdentityReference u1 = new OaIdentityReference();
        u1.setId(33645001L);
        u1.setName("郝俊峰");
        OaIdentityReference u2 = new OaIdentityReference();
        u2.setId(33645006L);
        u2.setName("李晨");
        OaIdentityReference u3 = new OaIdentityReference();
        u3.setId(33645007L);
        u3.setName("王子涵");

        when(identityMapper.users(List.of(33645001L, 33645006L, 33645007L), 100000L))
            .thenReturn(List.of(u1, u2, u3));

        enricher.enrich(List.of(e1, e2));

        verify(identityMapper, times(1)).users(List.of(33645001L, 33645006L, 33645007L), 100000L);
        assertEquals(List.of("郝俊峰", "李晨", "王子涵"), e1.getAttendeeNames());
        assertEquals(3, e1.getAttendeeUsers().size());
        assertEquals("郝俊峰", e1.getAttendeeUsers().get(0).getName());
        assertEquals(List.of("李晨", "王子涵"), e2.getAttendeeNames());
    }
}
