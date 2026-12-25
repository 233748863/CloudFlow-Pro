package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaAssetDepreciationSchedule;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 资产折旧计划视图对象
 */
@Data
public class AssetDepreciationScheduleVO {

    private Long scheduleId;
    private Long tenantId;
    private Long assetId;
    private String assetName;
    private Integer periodNo;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate periodDate;

    private BigDecimal depreciationAmount;
    private BigDecimal accumulatedAmount;
    private BigDecimal netValue;
    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime postTime;

    private Long postBy;
    private String remark;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public Long getRecordId() {
        return scheduleId;
    }

    public String getPeriodMonth() {
        return periodDate == null ? null : periodDate.toString().substring(0, 7);
    }

    public BigDecimal getNetValueAfter() {
        return netValue;
    }

    public static AssetDepreciationScheduleVO from(OaAssetDepreciationSchedule entity) {
        if (entity == null) {
            return null;
        }
        AssetDepreciationScheduleVO vo = new AssetDepreciationScheduleVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
