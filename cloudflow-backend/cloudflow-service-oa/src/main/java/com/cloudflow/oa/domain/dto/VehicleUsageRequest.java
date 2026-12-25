package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.VehicleUsage;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用车申请请求/查询参数
 */
@Data
public class VehicleUsageRequest {

    private Long usageId;
    private Long vehicleId;
    private Long applicantId;
    private Long driverId;
    private Integer driverMode;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    private String destination;
    private String returnLocation;
    private Integer isRoundTrip;
    private String reason;
    private Integer passengerCount;
    private String passengers;
    private String attachmentUrl;
    private BigDecimal startMileage;
    private BigDecimal endMileage;
    private String status;
    private Integer version;
    private String vehiclePlate;
    private String applicantName;

    public VehicleUsage toEntity() {
        VehicleUsage entity = new VehicleUsage();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
