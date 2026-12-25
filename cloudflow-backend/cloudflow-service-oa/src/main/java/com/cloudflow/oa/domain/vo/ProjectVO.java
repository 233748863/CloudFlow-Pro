package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaProject;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class ProjectVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long projectId;
    private Long tenantId;
    private String instanceId;
    private String projectNo;
    private String projectName;
    private String projectType;
    private Long customerId;
    private String customerName;
    private Long contractId;
    private String contractNo;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate actualStartDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate actualEndDate;
    private BigDecimal budgetAmount;
    private BigDecimal actualCostAmount;
    private BigDecimal progress;
    private String priority;
    private String status;
    private String riskLevel;
    private String sourceType;
    private Long sourceId;
    private String sourceName;
    private Integer baselineVersion;
    private String attachmentUrl;
    private String remark;
    private Integer deleted;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
    private BigDecimal estimatedCost;
    private BigDecimal laborCostAmount;
    private BigDecimal purchaseCostAmount;
    private BigDecimal otherCostAmount;
    private BigDecimal billableAmount;
    private BigDecimal billedAmount;
    private BigDecimal grossMargin;
    private BigDecimal grossMarginRate;
    private BigDecimal actualHours;
    private String percentCompleteMode;

    public static ProjectVO from(OaProject entity, boolean canViewCost) {
        if (entity == null) {
            return null;
        }
        ProjectVO vo = new ProjectVO();
        BeanUtils.copyProperties(entity, vo);
        if (!canViewCost) {
            vo.maskCost();
        }
        return vo;
    }

    public void maskCost() {
        this.laborCostAmount = null;
        this.actualCostAmount = null;
        this.estimatedCost = null;
        this.grossMargin = null;
        this.grossMarginRate = null;
    }
}
