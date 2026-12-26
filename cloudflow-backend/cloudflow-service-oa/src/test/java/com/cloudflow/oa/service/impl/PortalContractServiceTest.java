package com.cloudflow.oa.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.PortalContractVO;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.security.portal.PortalIdentity;
import com.cloudflow.common.security.portal.PortalTokens;
import com.cloudflow.oa.mapper.PortalContractMapper;
import com.cloudflow.oa.service.remote.OaWorkflowQueryClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PortalContractServiceTest {

    @BeforeEach
    void setUp() {
        UserContext.setTenantId(10L);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void listOnlyReturnsContractsWithApprovedPastEndTimeWorkflowInstance() {
        PortalTokens tokens = mock(PortalTokens.class);
        PortalContractMapper mapper = mock(PortalContractMapper.class);
        OaPortalIdentityVerifier verifier = mock(OaPortalIdentityVerifier.class);
        OaWorkflowQueryClient wfClient = mock(OaWorkflowQueryClient.class);
        PortalContractService service = new PortalContractService(tokens, mapper, verifier, wfClient);

        PortalIdentity identity = new PortalIdentity(1L, 10L, 20L, 30L, 1, 1);
        when(tokens.verify("tok")).thenReturn(identity);
        when(verifier.isActive(identity)).thenReturn(true);

        PortalContractMapper.ContractApprovalRef approvedRef = new PortalContractMapper.ContractApprovalRef(11L, "inst-11");
        PortalContractMapper.ContractApprovalRef runningRef = new PortalContractMapper.ContractApprovalRef(12L, "inst-12");
        when(mapper.approvalCandidates(eq(identity), eq(null), any(LocalDateTime.class)))
                .thenReturn(List.of(approvedRef, runningRef));

        OaRemoteModels.WfInstanceVO inst11 = new OaRemoteModels.WfInstanceVO();
        inst11.setInstanceId("inst-11");
        inst11.setBusinessKey("CONTRACT:11");
        inst11.setProcessDefKey("biz_contract");
        inst11.setStatus("PASSED");
        inst11.setEndTime(LocalDateTime.now().minusMinutes(1));

        OaRemoteModels.WfInstanceVO inst12 = new OaRemoteModels.WfInstanceVO();
        inst12.setInstanceId("inst-12");
        inst12.setBusinessKey("CONTRACT:12");
        inst12.setProcessDefKey("biz_contract");
        inst12.setStatus("RUNNING");
        inst12.setEndTime(null);

        when(wfClient.batchInstances(eq(10L), eq(List.of("inst-11", "inst-12"))))
                .thenReturn(R.ok(List.of(inst11, inst12)));

        PortalContractVO vo = new PortalContractVO();
        vo.setContractId("11");
        vo.setContractNo("CT-011");
        Page<PortalContractVO> page = new Page<>(1, 10);
        page.setRecords(List.of(vo));
        page.setTotal(1L);

        when(mapper.opened(any(Page.class), eq(identity), eq(null), any(LocalDateTime.class), eq(List.of(11L))))
                .thenReturn(page);

        PageResult<PortalContractVO> result = service.list("tok", null, 1, 10);
        assertEquals(1L, result.getTotal());
        assertEquals("11", result.getItems().get(0).getContractId());
    }

    @Test
    void detailThrows404WhenWorkflowInstanceNotApproved() {
        PortalTokens tokens = mock(PortalTokens.class);
        PortalContractMapper mapper = mock(PortalContractMapper.class);
        OaPortalIdentityVerifier verifier = mock(OaPortalIdentityVerifier.class);
        OaWorkflowQueryClient wfClient = mock(OaWorkflowQueryClient.class);
        PortalContractService service = new PortalContractService(tokens, mapper, verifier, wfClient);

        PortalIdentity identity = new PortalIdentity(1L, 10L, 20L, 30L, 1, 1);
        when(tokens.verify("tok")).thenReturn(identity);
        when(verifier.isActive(identity)).thenReturn(true);
        when(mapper.approvalCandidate(eq(identity), eq(12L), any(LocalDateTime.class)))
                .thenReturn(new PortalContractMapper.ContractApprovalRef(12L, "inst-12"));

        OaRemoteModels.WfInstanceVO rejected = new OaRemoteModels.WfInstanceVO();
        rejected.setInstanceId("inst-12");
        rejected.setBusinessKey("CONTRACT:12");
        rejected.setProcessDefKey("biz_contract");
        rejected.setStatus("REJECTED");
        rejected.setEndTime(LocalDateTime.now().minusMinutes(1));
        when(wfClient.batchInstances(10L, List.of("inst-12"))).thenReturn(R.ok(List.of(rejected)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail("tok", 12L));
        assertEquals(404, ex.getCode());
    }
}
