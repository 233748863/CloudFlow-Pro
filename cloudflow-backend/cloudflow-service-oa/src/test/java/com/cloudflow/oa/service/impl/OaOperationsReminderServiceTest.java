package com.cloudflow.oa.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.redis.core.SysConfigHelper;
import com.cloudflow.oa.mapper.OaIdentityReferenceMapper;
import com.cloudflow.oa.mapper.OaOperationsReminderMapper;
import com.cloudflow.oa.service.remote.OaHrQueryClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OaOperationsReminderServiceTest {

    @BeforeEach
    void setUp() {
        UserContext.setTenantId(10L);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void timesheetFilingOnlyRemindsActiveEmployeesInProjectsWhoHaveNotSubmitted() {
        OaOperationsReminderMapper query = mock(OaOperationsReminderMapper.class);
        OaSupplierGovernanceService governance = mock(OaSupplierGovernanceService.class);
        OaIdentityReferenceMapper identities = mock(OaIdentityReferenceMapper.class);
        OaReminderService reminders = mock(OaReminderService.class);
        SysConfigHelper config = mock(SysConfigHelper.class);
        OaHrQueryClient hrClient = mock(OaHrQueryClient.class);
        OaRemoteReferenceService remoteRef = mock(OaRemoteReferenceService.class);

        OaOperationsReminderService service = new OaOperationsReminderService(
                query, governance, identities, reminders, config, hrClient, remoteRef);

        when(query.activeProjectUserIds(eq(10L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(201L, 202L, 203L));
        when(query.submittedTimesheetEmployeeIds(eq(10L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(1002L));

        OaRemoteModels.EmployeeRefVO emp1 = employee(1001L, 201L, "张三");
        OaRemoteModels.EmployeeRefVO emp2 = employee(1002L, 202L, "李四");
        OaRemoteModels.EmployeeRefVO emp3 = employee(1003L, 203L, "王五");
        when(hrClient.activeEmployees(10L, null, null)).thenReturn(R.ok(List.of(emp1, emp2, emp3)));

        OaRemoteModels.UserOptionVO activeUser1 = new OaRemoteModels.UserOptionVO();
        activeUser1.setUserId(201L);
        activeUser1.setUserName("zhangsan");
        when(remoteRef.userMap(10L, Set.of(201L, 203L), false)).thenReturn(Map.of(201L, activeUser1));

        int count = service.timesheetFiling();
        assertEquals(1, count);
        verify(reminders).send(eq(201L), eq("TIMESHEET_FILING"), eq("1001"), anyString(), anyString(), anyString());
    }

    private static OaRemoteModels.EmployeeRefVO employee(Long id, Long userId, String name) {
        OaRemoteModels.EmployeeRefVO vo = new OaRemoteModels.EmployeeRefVO();
        vo.setId(id);
        vo.setTenantId(10L);
        vo.setUserId(userId);
        vo.setName(name);
        return vo;
    }
}
