package com.cloudflow.hr.domain.vo.grievance;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 员工申诉详情聚合 VO。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HrGrievanceDetailVO", description = "员工申诉详情聚合 VO")
public class HrGrievanceDetailVO {

    private HrGrievanceVO grievance;
    private List<HrGrievanceRecordVO> records;
    private boolean canAssign;
}
