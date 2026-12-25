package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaAssetMaintenanceTask;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 资产维保任务视图对象
 */
@Data
public class AssetMaintenanceTaskVO {

    private Long taskId;
    private Long tenantId;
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
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static AssetMaintenanceTaskVO from(OaAssetMaintenanceTask entity) {
        if (entity == null) {
            return null;
        }
        AssetMaintenanceTaskVO vo = new AssetMaintenanceTaskVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
