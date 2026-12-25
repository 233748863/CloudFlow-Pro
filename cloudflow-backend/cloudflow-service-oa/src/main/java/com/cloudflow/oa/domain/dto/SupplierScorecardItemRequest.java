package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaSupplierScorecard;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 供应商评分卡主体请求参数
 */
@Data
public class SupplierScorecardItemRequest {

    private Long scorecardId;
    private Long supplierId;
    private String periodType;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate periodStart;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate periodEnd;

    private BigDecimal totalScore;
    private String standing;
    private String indicatorColor;
    private Integer warnFlag;
    private Integer preventFlag;
    private String remark;
    private String status;
    private Integer version;

    public OaSupplierScorecard toEntity() {
        OaSupplierScorecard entity = new OaSupplierScorecard();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
