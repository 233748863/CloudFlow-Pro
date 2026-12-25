package com.cloudflow.crm.domain.vo;

import com.cloudflow.crm.domain.CrmSalesTarget;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CrmSalesTargetVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long salesTargetId;
    private Long tenantId;
    private String targetNo;
    private String targetName;
    private String dimensionType;
    private String periodType;
    private Integer targetYear;
    private Integer targetPeriod;
    private Long deptId;
    private String deptName;
    private Long ownerId;
    private String ownerName;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal targetAmount;
    private String calculationBasis;
    private String currency;
    private String status;
    private String remark;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal achievedAmount;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal completionRate;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal gapAmount;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal baselineAmount;
    private String periodLabel;

    public static CrmSalesTargetVO from(CrmSalesTarget entity) {
        if (entity == null) {
            return null;
        }
        CrmSalesTargetVO vo = new CrmSalesTargetVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
