package com.cloudflow.hr.domain.vo.settlement;

import com.cloudflow.hr.domain.vo.lifecycle.HrLifecycleApplicationVO;
import com.cloudflow.hr.domain.vo.lifecycle.HrLifecycleTaskVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 离职结算全链路一体抽屉聚合 VO（交接任务 + 离职面谈 + 补偿结算单 + 补偿规则）。
 */
@Data
@Schema(name = "HrSettlementWorkspaceVO", description = "离职结算一体抽屉聚合 VO")
public class HrSettlementWorkspaceVO {

    @Schema(description = "离职结算单详情")
    private HrSettlementView settlement;

    @Schema(description = "关联离职生命周期申请")
    private HrLifecycleApplicationVO lifecycleApplication;

    @Schema(description = "离职交接任务列表")
    private List<HrLifecycleTaskVO> handoverTasks;

    @Schema(description = "关联离职面谈记录")
    private HrExitInterviewView exitInterview;
}
