package com.cloudflow.hr.domain.vo.employee;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * 员工用工合规风险预警项视图
 */
@Data
public class HrComplianceAlertVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** UNSIGNED_CONTRACT_RISK / PROBATION_EXPIRING / CONTRACT_EXPIRING / OPEN_ENDED_CONTRACT_REQUIRED */
    private String alertType;
    /** CRITICAL / HIGH / MEDIUM */
    private String severity;
    private Long employeeId;
    private String employeeNo;
    private String employeeName;
    private Long deptId;
    private Long contractId;
    private String contractNo;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dueDate;
    private long daysRemaining;
    private String title;
    private String detail;
}
