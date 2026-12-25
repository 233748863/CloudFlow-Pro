package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaSupplierScoreCriteria;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 供应商评分维度视图对象
 */
@Data
public class SupplierScoreCriteriaVO {

    private Long criteriaId;
    private Long tenantId;
    private Long scorecardId;
    private String criteriaCode;
    private String criteriaName;
    private BigDecimal weight;
    private BigDecimal score;
    private BigDecimal maxScore;
    private String dataSource;
    private BigDecimal autoValue;
    private String remark;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static SupplierScoreCriteriaVO from(OaSupplierScoreCriteria entity) {
        if (entity == null) {
            return null;
        }
        SupplierScoreCriteriaVO vo = new SupplierScoreCriteriaVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
