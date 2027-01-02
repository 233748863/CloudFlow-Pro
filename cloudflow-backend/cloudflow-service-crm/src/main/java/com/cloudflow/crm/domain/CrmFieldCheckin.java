package com.cloudflow.crm.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("crm_field_checkin")
public class CrmFieldCheckin implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long checkinId;
    private Long tenantId;
    private Long customerId;
    private String customerName;
    private Long opportunityId;
    private Long userId;
    private String userName;
    private String visitType;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String address;
    private Integer distanceMeters;
    private Integer geofenceValidFlag;
    private String photoUrl;
    private String visitSummary;
    private String nextStep;
    private LocalDateTime checkinTime;
    private Integer deleted;
    private String createBy;
    private LocalDateTime createTime;
}
