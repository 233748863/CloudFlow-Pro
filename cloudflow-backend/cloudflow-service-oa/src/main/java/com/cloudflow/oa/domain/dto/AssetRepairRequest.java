package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaAssetRepair;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 资产维修单请求参数
 */
@Data
public class AssetRepairRequest {

    private Long repairId;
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
    private Integer version;

    public OaAssetRepair toEntity() {
        OaAssetRepair entity = new OaAssetRepair();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
