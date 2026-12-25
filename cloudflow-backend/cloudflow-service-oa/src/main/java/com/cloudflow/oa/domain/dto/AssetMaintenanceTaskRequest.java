package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaAssetMaintenanceTask;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 资产维保任务完成请求参数
 */
@Data
public class AssetMaintenanceTaskRequest {

    private Long taskId;
    private Long planId;
    private Long assetId;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate plannedDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate actualDate;

    private Long executorId;
    private String executorName;
    private String result;
    private BigDecimal cost;
    private String description;
    private String attachmentUrl;
    private String status;
    private Integer version;

    public OaAssetMaintenanceTask toEntity() {
        OaAssetMaintenanceTask entity = new OaAssetMaintenanceTask();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
