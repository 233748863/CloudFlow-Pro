package com.cloudflow.hr.service;

import com.cloudflow.hr.domain.vo.settlement.HrSettlementAssetObservationVO;
import com.cloudflow.hr.domain.vo.settlement.HrSettlementView;
import com.cloudflow.hr.domain.vo.settlement.HrSettlementWorkspaceVO;
import com.cloudflow.hr.mapper.HrExitInterviewMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 离职结算一体抽屉聚合服务（一次请求返回结算单、离职申请、交接任务与离职面谈）。
 */
@Service
@RequiredArgsConstructor
public class HrSettlementWorkspaceService {

    private final HrSettlementDraftService settlementDraftService;
    private final HrLifecycleService lifecycleService;
    private final HrExitInterviewMapper exitInterviewMapper;
    private final HrExitInterviewService exitInterviewService;

    public HrSettlementWorkspaceVO getWorkspace(Long settlementId) {
        HrSettlementView settlement = settlementDraftService.detail(settlementId);
        HrSettlementWorkspaceVO workspace = new HrSettlementWorkspaceVO();
        workspace.setSettlement(settlement);

        Long appId = settlement.lifecycleApplicationId();
        if (appId != null) {
            try {
                workspace.setLifecycleApplication(lifecycleService.getApplication(appId));
                workspace.setHandoverTasks(lifecycleService.listTasks(appId));
            } catch (RuntimeException ignored) {
                workspace.setHandoverTasks(List.of());
            }
            Long interviewId = exitInterviewMapper.selectLatestIdByApplicationId(HrRuleSupport.tenantId(), appId);
            if (interviewId != null) {
                try {
                    workspace.setExitInterview(exitInterviewService.detail(interviewId));
                } catch (RuntimeException ignored) {
                    workspace.setExitInterview(null);
                }
            }
        } else {
            workspace.setHandoverTasks(List.of());
        }
        return workspace;
    }

    public HrSettlementAssetObservationVO assetObservation(Long settlementId, Long itemId) {
        return new HrSettlementAssetObservationVO(settlementDraftService.assetObservation(settlementId, itemId));
    }
}
