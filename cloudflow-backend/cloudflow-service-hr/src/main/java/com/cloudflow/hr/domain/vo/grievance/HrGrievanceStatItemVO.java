package com.cloudflow.hr.domain.vo.grievance;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 申诉统计分布项 VO。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HrGrievanceStatItemVO", description = "申诉统计分布项 VO")
public class HrGrievanceStatItemVO {

    private String name;
    private Long value;
}
