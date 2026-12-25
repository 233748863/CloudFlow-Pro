package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.VehicleViolation;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车辆违章记录请求/查询参数
 */
@Data
public class VehicleViolationRequest {

    private Long violationId;
    private Long vehicleId;
    private Long usageId;
    private Long driverId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime violationTime;

    private String violationAddress;
    private String violationReason;
    private BigDecimal penaltyAmount;
    private Integer points;
    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime handledTime;

    private Long handlerId;
    private String remark;
    private String attachmentUrl;
    private Integer version;

    public VehicleViolation toEntity() {
        VehicleViolation entity = new VehicleViolation();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
