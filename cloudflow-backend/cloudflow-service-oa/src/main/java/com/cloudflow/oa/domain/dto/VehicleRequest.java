package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.SysVehicle;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车辆信息请求/查询参数
 */
@Data
public class VehicleRequest {

    private Long vehicleId;
    private String licensePlate;
    private String brand;
    private String model;
    private String color;
    private Integer capacity;
    private String status;
    private BigDecimal mileage;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDateTime purchaseDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDateTime insuranceExpiry;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDateTime annualInspectionExpiry;

    private BigDecimal maintenanceCycleKm;
    private BigDecimal nextMaintenanceMileage;
    private Long managerUserId;
    private String location;
    private String remark;
    private Integer version;

    public SysVehicle toEntity() {
        SysVehicle entity = new SysVehicle();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
