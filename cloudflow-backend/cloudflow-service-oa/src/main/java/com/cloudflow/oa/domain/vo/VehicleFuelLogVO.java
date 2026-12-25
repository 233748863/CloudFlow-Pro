package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.VehicleFuelLog;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 车辆油耗记录视图对象
 */
@Data
public class VehicleFuelLogVO {

    private Long fuelLogId;
    private Long tenantId;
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
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private String vehiclePlate;

    public static VehicleFuelLogVO from(VehicleFuelLog entity) {
        if (entity == null) {
            return null;
        }
        VehicleFuelLogVO vo = new VehicleFuelLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
