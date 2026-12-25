package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaAssetMaintenancePlan;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;

/**
 * 资产维保计划请求参数
 */
@Data
public class AssetMaintenancePlanRequest {

    private Long planId;
    private Long assetId;
    private String planName;
    private String maintenanceType;
    private String frequency;
    private Integer customIntervalDays;
    private Long responsibleId;
    private String responsibleName;
    private Long supplierId;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate nextDueDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate lastCompletedDate;

    private Integer reminderDays;
    private String status;
    private Integer version;

    public OaAssetMaintenancePlan toEntity() {
        OaAssetMaintenancePlan entity = new OaAssetMaintenancePlan();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
