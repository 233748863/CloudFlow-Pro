package com.cloudflow.crm.domain.vo;

import com.cloudflow.common.sensitive.annotation.Sensitive;
import com.cloudflow.common.sensitive.enums.SensitiveType;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CrmCustomerVO {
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
    @Sensitive(type = SensitiveType.EMAIL)
    private String email;
    private String website;
    private String province;
    private String city;
    @Sensitive(type = SensitiveType.ADDRESS)
    private String address;
    @Sensitive(type = SensitiveType.DEFAULT)
    private String creditCode;
    private String healthLevel;
    private String healthReason;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastFollowUpTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextFollowUpTime;
    private String poolFlag;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime pooledTime;
    private Long originalOwnerId;
    private String originalOwnerName;
    private String remark;
    private String status;
    private Long territoryId;
    private String marketSegment;
    private String employeeScale;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal annualRevenue;
    private Integer unsubscribeFlag;
    private Long campaignId;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
