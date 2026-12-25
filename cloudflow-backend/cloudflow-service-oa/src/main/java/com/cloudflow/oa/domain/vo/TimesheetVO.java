package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaTimesheet;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class TimesheetVO implements Serializable {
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
    private String instanceId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submitTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime approveTime;
    private String rejectReason;
    private Integer deleted;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static TimesheetVO from(OaTimesheet entity, boolean canViewCost) {
        if (entity == null) {
            return null;
        }
        TimesheetVO vo = new TimesheetVO();
        BeanUtils.copyProperties(entity, vo);
        if (!canViewCost) {
            vo.setCostingAmount(null);
        }
        return vo;
    }
}
