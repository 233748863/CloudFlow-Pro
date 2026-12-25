package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaAssetMaintenancePlan;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 资产维保计划视图对象
 */
@Data
public class AssetMaintenancePlanVO {

    private Long planId;
    private Long tenantId;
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
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static AssetMaintenancePlanVO from(OaAssetMaintenancePlan entity) {
        if (entity == null) {
            return null;
        }
        AssetMaintenancePlanVO vo = new AssetMaintenancePlanVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
