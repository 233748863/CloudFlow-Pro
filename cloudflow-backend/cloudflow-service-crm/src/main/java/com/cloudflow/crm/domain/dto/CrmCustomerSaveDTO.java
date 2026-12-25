package com.cloudflow.crm.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CrmCustomerSaveDTO {
    private Long customerId;
    private String customerCode;
    private String customerName;
    private String customerType;
    private String industry;
    private String levelCode;
    private String source;
    private String customerTags;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
    private String phone;
    private String email;
    private String website;
    private String province;
    private String city;
    private String address;
    private String creditCode;
    private String healthLevel;
    private String healthReason;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastFollowUpTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextFollowUpTime;
    private String poolFlag;
    private String remark;
    private String status;
    private Long territoryId;
    private String marketSegment;
    private String employeeScale;
    private BigDecimal annualRevenue;
    private Integer unsubscribeFlag;
    private Long campaignId;
    private Integer version;
}
