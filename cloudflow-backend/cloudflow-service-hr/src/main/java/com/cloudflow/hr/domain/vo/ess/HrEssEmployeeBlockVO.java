package com.cloudflow.hr.domain.vo.ess;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;

/**
 * 员工自助首页个人档案摘要块 VO。
 */
@Data
@Schema(name = "HrEssEmployeeBlockVO", description = "员工自助个人档案摘要 VO")
public class HrEssEmployeeBlockVO {

    private Long employeeId;
    private String employeeNo;
    private String name;
    private String employeeStatus;
    private LocalDate hireDate;
    private Long deptId;
    private String deptName;
    private Long positionId;
    private String positionName;
}
