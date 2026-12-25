package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.VehicleFuelLog;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 车辆油耗记录请求参数
 */
@Data
public class VehicleFuelLogRequest {

    private Long fuelLogId;
    private Long vehicleId;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate fuelDate;

    private String fuelType;
    private BigDecimal liters;
    private BigDecimal unitPrice;
    private BigDecimal totalAmount;
    private BigDecimal startMileage;
    private BigDecimal endMileage;
    private BigDecimal driveDistance;
    private BigDecimal fuelPer100km;
    private String stationName;
    private String receiptUrl;
    private Long driverId;
    private String driverName;
    private String remark;

    public VehicleFuelLog toEntity() {
        VehicleFuelLog entity = new VehicleFuelLog();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
