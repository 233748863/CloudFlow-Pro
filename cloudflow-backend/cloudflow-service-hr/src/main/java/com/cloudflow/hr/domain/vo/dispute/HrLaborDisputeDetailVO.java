package com.cloudflow.hr.domain.vo.dispute;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 劳动争议单请求聚合详情 VO（争议主单 + 调解记录 + 仲裁记录 + 证据材料）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HrLaborDisputeDetailVO", description = "劳动争议聚合详情 VO")
public class HrLaborDisputeDetailVO {

    private HrLaborDisputeVO dispute;
    private List<HrDisputeMediationVO> mediations;
    private List<HrDisputeArbitrationVO> arbitrations;
    private List<HrDisputeEvidenceVO> evidence;
}
