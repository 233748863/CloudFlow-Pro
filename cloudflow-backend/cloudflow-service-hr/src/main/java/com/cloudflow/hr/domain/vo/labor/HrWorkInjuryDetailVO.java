package com.cloudflow.hr.domain.vo.labor;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 工伤单请求聚合详情 VO（工伤主单 + 调查 + 医疗 + 赔偿 + 康复）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HrWorkInjuryDetailVO", description = "工伤聚合详情 VO")
public class HrWorkInjuryDetailVO {

    private HrWorkInjuryVO injury;
    private List<HrWorkInjuryInvestigationVO> investigations;
    private List<HrWorkInjuryTreatmentVO> treatments;
    private List<HrWorkInjuryCompensationVO> compensations;
    private List<HrWorkInjuryRehabilitationVO> rehabilitations;
}
