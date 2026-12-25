package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaSupplierScoreCriteria;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;

/**
 * 供应商评分维度请求参数
 */
@Data
public class SupplierScoreCriteriaRequest {

    private Long criteriaId;
    private Long scorecardId;
    private String criteriaCode;
    private String criteriaName;
    private BigDecimal weight;
    private BigDecimal score;
    private BigDecimal maxScore;
    private String dataSource;
    private BigDecimal autoValue;
    private String remark;

    public OaSupplierScoreCriteria toEntity() {
        OaSupplierScoreCriteria entity = new OaSupplierScoreCriteria();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
