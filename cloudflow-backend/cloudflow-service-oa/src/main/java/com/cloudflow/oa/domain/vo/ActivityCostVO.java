package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaActivityCost;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class ActivityCostVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long costId;
    private Long tenantId;
    private Long activityTypeId;
    private Long employeeId;
    private Long jobLevelId;
    private BigDecimal costingRate;
    private BigDecimal billingRate;
    private String currency;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveStart;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveEnd;
    private String status;
    private Integer deleted;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ActivityCostVO from(OaActivityCost entity, boolean canViewCost) {
        if (entity == null) {
            return null;
        }
        ActivityCostVO vo = new ActivityCostVO();
        BeanUtils.copyProperties(entity, vo);
        if (!canViewCost) {
            vo.setCostingRate(null);
        }
        return vo;
    }
}
