package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.VehicleViolation;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车辆违章记录视图对象
 */
@Data
public class VehicleViolationVO {

    private Long violationId;
    private Long tenantId;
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
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private String vehiclePlate;
    private String driverName;

    public static VehicleViolationVO from(VehicleViolation entity) {
        if (entity == null) {
            return null;
        }
        VehicleViolationVO vo = new VehicleViolationVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
