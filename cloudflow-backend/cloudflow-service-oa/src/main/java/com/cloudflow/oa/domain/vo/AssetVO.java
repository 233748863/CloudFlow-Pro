package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.SysAsset;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 固定资产视图对象
 */
@Data
public class AssetVO {

    private Long assetId;
    private Long tenantId;
    private String assetCode;
    private String name;
    private String model;
    private String status;
    private BigDecimal purchaseAmount;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate purchaseDate;

    private Long ownerId;
    private String location;
    private String remark;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private Long categoryId;
    private Long custodianId;
    private String custodianName;
    private Long deptId;
    private String deptName;
    private String locationDetail;
    private BigDecimal salvageValue;
    private Integer usefulLifeMonths;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate availableFromDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate disposalDate;

    private Integer depreciationFlag;
    private String depreciationMethod;
    private String depreciationFrequency;
    private BigDecimal openingAccumulatedDepreciation;
    private BigDecimal accumulatedDepreciation;
    private BigDecimal netBookValue;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate nextDepreciationDate;

    private Integer depreciationCompletedFlag;
    private String insurancePolicyNo;
    private String insurerName;
    private BigDecimal insuredValue;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate insuranceStartDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate insuranceEndDate;

    private Integer insuranceReminderDays;
    private Integer maintenanceRequiredFlag;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate warrantyExpireDate;

    public BigDecimal getPurchasePrice() {
        return purchaseAmount;
    }

    public BigDecimal getNetValue() {
        return netBookValue;
    }

    public static AssetVO from(SysAsset entity) {
        if (entity == null) {
            return null;
        }
        AssetVO vo = new AssetVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
