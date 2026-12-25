package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.VehicleMaintenance;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 车辆维保记录请求/查询参数
 */
@Data
public class VehicleMaintenanceRequest {

    private Long maintenanceId;
    private Long vehicleId;
    private String maintenanceType;
    private String status;
    private String title;
    private String description;
    private String providerName;
    private BigDecimal costAmount;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate maintenanceDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate nextMaintenanceDate;

    private BigDecimal mileageAtService;
    private BigDecimal nextMaintenanceMileage;
    private String attachmentUrl;
    private Integer version;

    public VehicleMaintenance toEntity() {
        VehicleMaintenance entity = new VehicleMaintenance();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
