package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaActivityCost;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ActivityCostRequest implements Serializable {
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
    private Integer version;

    public OaActivityCost toEntity() {
        OaActivityCost entity = new OaActivityCost();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
