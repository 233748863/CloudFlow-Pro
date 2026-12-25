package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaTimesheetDetail;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
public class TimesheetDetailItemVO implements Serializable {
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
    private Integer deleted;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static TimesheetDetailItemVO from(OaTimesheetDetail entity, boolean canViewCost) {
        if (entity == null) {
            return null;
        }
        TimesheetDetailItemVO vo = new TimesheetDetailItemVO();
        BeanUtils.copyProperties(entity, vo);
        if (!canViewCost) {
            vo.setCostingRate(null);
            vo.setCostingAmount(null);
        }
        return vo;
    }
}
