package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaTimesheetDetail;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class TimesheetDetailItemRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long detailId;
    private Long tenantId;
    private Long timesheetId;
    private Long projectId;
    private String projectName;
    private Long taskId;
    private Long activityTypeId;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate workDate;
    @JsonFormat(pattern = "HH:mm:ss")
    private LocalTime fromTime;
    @JsonFormat(pattern = "HH:mm:ss")
    private LocalTime toTime;
    private BigDecimal hours;
    private Integer billableFlag;
    private BigDecimal costingRate;
    private BigDecimal costingAmount;
    private BigDecimal billingRate;
    private BigDecimal billingAmount;
    private Long reversalOfDetailId;
    private String description;

    public OaTimesheetDetail toEntity() {
        OaTimesheetDetail entity = new OaTimesheetDetail();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
