package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.VehicleUsage;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用车申请与记录视图对象
 */
@Data
public class VehicleUsageVO {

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

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualStartTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualEndTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dispatchTime;

    private String dispatchRemark;
    private String returnRemark;
    private String status;
    private String processInstanceId;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private Long tenantId;
    private String vehiclePlate;
    private String applicantName;
    private Long deptId;
    private String driverName;
    private BigDecimal totalExpenseAmount;
    private BigDecimal tripDistance;

    public static VehicleUsageVO from(VehicleUsage entity) {
        if (entity == null) {
            return null;
        }
        VehicleUsageVO vo = new VehicleUsageVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
