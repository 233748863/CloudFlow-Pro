package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.VehicleMaintenance;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 车辆维保记录视图对象
 */
@Data
public class VehicleMaintenanceVO {

    private Long maintenanceId;
    private Long tenantId;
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
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private String vehiclePlate;

    public static VehicleMaintenanceVO from(VehicleMaintenance entity) {
        if (entity == null) {
            return null;
        }
        VehicleMaintenanceVO vo = new VehicleMaintenanceVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
