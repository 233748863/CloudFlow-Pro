package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaSupplierScorecard;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 供应商评分卡视图对象
 */
@Data
public class SupplierScorecardVO {

    private Long scorecardId;
    private Long tenantId;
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

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime calcTime;

    private Long calcBy;
    private String remark;
    private String status;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static SupplierScorecardVO from(OaSupplierScorecard entity) {
        if (entity == null) {
            return null;
        }
        SupplierScorecardVO vo = new SupplierScorecardVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
