package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaTimesheet;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class TimesheetRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long timesheetId;
    private Long tenantId;
    private String timesheetNo;
    private Long employeeId;
    private String employeeName;
    private Long deptId;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;
    private BigDecimal totalHours;
    private BigDecimal billableHours;
    private BigDecimal costingAmount;
    private BigDecimal billingAmount;
    private String status;
    private Integer version;

    public OaTimesheet toEntity() {
        OaTimesheet entity = new OaTimesheet();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
