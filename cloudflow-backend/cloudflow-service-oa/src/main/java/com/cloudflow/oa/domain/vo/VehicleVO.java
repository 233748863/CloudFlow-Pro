package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.SysVehicle;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车辆信息视图对象
 */
@Data
public class VehicleVO {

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
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private Long tenantId;
    private String runtimeStatus;
    private Long currentUsageId;
    private String currentUsageStatus;
    @JsonIgnore
    private Long currentApplicantId;
    @JsonIgnore
    private Long currentDriverId;
    private String currentUserName;
    private String currentDriverName;
    private String currentDestination;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedReturnTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextBookingStartTime;

    private String warningTags;
    private BigDecimal expenseAmount30d;

    public static VehicleVO from(SysVehicle entity) {
        if (entity == null) {
            return null;
        }
        VehicleVO vo = new VehicleVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
