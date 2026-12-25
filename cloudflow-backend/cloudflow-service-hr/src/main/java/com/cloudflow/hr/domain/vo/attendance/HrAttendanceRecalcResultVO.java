package com.cloudflow.hr.domain.vo.attendance;

import lombok.Data;

@Data
public class HrAttendanceRecalcResultVO {
    private Boolean asynchronous;
    private String executeNo;
    private Integer affected;
}
