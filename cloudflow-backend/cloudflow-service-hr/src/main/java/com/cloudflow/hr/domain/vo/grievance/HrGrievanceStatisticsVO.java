package com.cloudflow.hr.domain.vo.grievance;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 员工申诉统计 VO。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HrGrievanceStatisticsVO", description = "员工申诉统计 VO")
public class HrGrievanceStatisticsVO {

    private Integer total;
    private List<HrGrievanceStatItemVO> byType;
    private List<HrGrievanceStatItemVO> byDept;
    private List<HrGrievanceStatItemVO> byDuration;
}
