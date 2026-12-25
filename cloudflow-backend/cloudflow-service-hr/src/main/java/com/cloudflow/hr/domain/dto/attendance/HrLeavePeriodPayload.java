package com.cloudflow.hr.domain.dto.attendance;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;

@Data
public class HrLeavePeriodPayload {
    private Long periodId;
    private String periodName;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;
    private Integer defaultFlag;
    private String status;
    private String remark;
    private Integer version;
}
