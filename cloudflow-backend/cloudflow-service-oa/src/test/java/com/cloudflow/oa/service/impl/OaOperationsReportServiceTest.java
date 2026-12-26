package com.cloudflow.oa.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.oa.domain.dto.OaReportQuery;
import com.cloudflow.oa.domain.vo.report.ContractReportVO;
import com.cloudflow.oa.domain.vo.report.ProjectEffortReportVO;
import com.cloudflow.oa.mapper.OaOperationsReportMapper;
import com.cloudflow.oa.service.remote.OaHrQueryClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OaOperationsReportServiceTest {

    @BeforeEach
    void setUp() {
        UserContext.setTenantId(10L);
        UserContext.setUserId(1L);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void projectEffortResolvesSubmittedFlagForActiveAndResignedEmployees() {
        OaOperationsReportMapper mapper = mock(OaOperationsReportMapper.class);
        OaRfqAccessService rfqAccess = mock(OaRfqAccessService.class);
        OaHrQueryClient hrClient = mock(OaHrQueryClient.class);
        OaRemoteReferenceService remoteRef = mock(OaRemoteReferenceService.class);
        OaOperationsReportService service = new OaOperationsReportService(mapper, rfqAccess, hrClient, remoteRef);

        ProjectEffortReportVO.FilingRow rowActive = new ProjectEffortReportVO.FilingRow();
        rowActive.setProjectId(1L);
        rowActive.setUserId(101L);
        rowActive.setSubmittedFlag(0);

        ProjectEffortReportVO.FilingRow rowResigned = new ProjectEffortReportVO.FilingRow();
        rowResigned.setProjectId(1L);
        rowResigned.setUserId(102L);
        rowResigned.setSubmittedFlag(0);

        ProjectEffortReportVO.FilingRow rowUnsubmitted = new ProjectEffortReportVO.FilingRow();
        rowUnsubmitted.setProjectId(1L);
        rowUnsubmitted.setUserId(103L);
        rowUnsubmitted.setSubmittedFlag(0);

        when(mapper.projectLabor(any(OaReportQuery.class))).thenReturn(List.of());
        when(mapper.projectGantt(any(OaReportQuery.class))).thenReturn(List.of());
        when(mapper.projectFiling(any(OaReportQuery.class))).thenReturn(List.of(rowActive, rowResigned, rowUnsubmitted));
        when(mapper.projectTimesheetEmployeePairs(any(OaReportQuery.class))).thenReturn(List.of(
                new OaOperationsReportMapper.ProjectEmployeeSubmission(1L, 501L),
                new OaOperationsReportMapper.ProjectEmployeeSubmission(1L, 502L)
        ));

        OaRemoteModels.EmployeeRefVO activeEmp = new OaRemoteModels.EmployeeRefVO();
        activeEmp.setId(501L);
        activeEmp.setUserId(101L);
        when(hrClient.activeEmployees(10L, null, null)).thenReturn(R.ok(List.of(activeEmp)));

        OaRemoteModels.EmployeeRefVO resignedEmp = new OaRemoteModels.EmployeeRefVO();
        resignedEmp.setId(502L);
        resignedEmp.setUserId(102L);
        when(hrClient.employeeRecord(502L, 10L)).thenReturn(R.ok(resignedEmp));

        ProjectEffortReportVO result = service.projectEffort(LocalDate.now().minusDays(7), LocalDate.now());
        assertEquals(1, result.getFiling().get(0).getSubmittedFlag());
        assertEquals(1, result.getFiling().get(1).getSubmittedFlag());
        assertEquals(0, result.getFiling().get(2).getSubmittedFlag());
    }

    @Test
    void contractsHydratesOwnerNickNamesFromAuthReference() {
        OaOperationsReportMapper mapper = mock(OaOperationsReportMapper.class);
        OaRfqAccessService rfqAccess = mock(OaRfqAccessService.class);
        OaHrQueryClient hrClient = mock(OaHrQueryClient.class);
        OaRemoteReferenceService remoteRef = mock(OaRemoteReferenceService.class);
        OaOperationsReportService service = new OaOperationsReportService(mapper, rfqAccess, hrClient, remoteRef);

        ContractReportVO.RateRow r1 = new ContractReportVO.RateRow();
        r1.setGroupKey("88");
        r1.setGroupName("old-name");
        when(mapper.contractDashboard(any(OaReportQuery.class))).thenReturn(List.of());
        when(mapper.contractOverdue(any(OaReportQuery.class))).thenReturn(List.of());
        when(mapper.contractRates(any(OaReportQuery.class), eq("TYPE"))).thenReturn(List.of());
        when(mapper.contractRates(any(OaReportQuery.class), eq("COUNTERPARTY"))).thenReturn(List.of());
        when(mapper.contractRates(any(OaReportQuery.class), eq("OWNER"))).thenReturn(new ArrayList<>(List.of(r1)));

        OaRemoteModels.UserOptionVO user = new OaRemoteModels.UserOptionVO();
        user.setUserId(88L);
        user.setNickName("张经理");
        when(remoteRef.userMap(10L, Set.of(88L), true)).thenReturn(Map.of(88L, user));

        ContractReportVO report = service.contracts(null, null);
        assertEquals("张经理", report.getByOwner().get(0).getGroupName());
    }
}
