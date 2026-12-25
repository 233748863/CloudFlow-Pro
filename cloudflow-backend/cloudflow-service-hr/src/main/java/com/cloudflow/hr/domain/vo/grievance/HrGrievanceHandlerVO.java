package com.cloudflow.hr.domain.vo.grievance;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 申诉可选处理人 VO。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HrGrievanceHandlerVO", description = "申诉可选处理人 VO")
public class HrGrievanceHandlerVO {

    private Long userId;
    private String userName;
}
