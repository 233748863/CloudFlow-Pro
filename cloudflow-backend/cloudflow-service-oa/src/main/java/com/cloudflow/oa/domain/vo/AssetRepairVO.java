package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaAssetRepair;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 资产维修单视图对象
 */
@Data
public class AssetRepairVO {

    private Long repairId;
    private Long tenantId;
    private String repairNo;
    private Long assetId;
    private String assetName;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate failureDate;

    private Long reportBy;
    private String faultDescription;
    private String repairStatus;
    private String actionsPerformed;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate completionDate;

    private BigDecimal downtimeHours;
    private BigDecimal repairCost;
    private Integer capitalizeFlag;
    private Integer lifeExtensionMonths;
    private Long supplierId;
    private String repairerName;
    private String attachmentUrl;
    private String instanceId;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public BigDecimal getEstimatedCost() {
        return repairCost;
    }

    public BigDecimal getActualCost() {
        return repairCost;
    }

    public String getVendorName() {
        return repairerName;
    }

    public String getStatus() {
        return repairStatus;
    }

    public static AssetRepairVO from(OaAssetRepair entity) {
        if (entity == null) {
            return null;
        }
        AssetRepairVO vo = new AssetRepairVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
