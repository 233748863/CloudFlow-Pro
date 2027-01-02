package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmLeadConvertDTO {
    private Long leadId;
    /** 合并到已有客户ID（非空时跳过新建客户，直接并入已有客户并迁移联系人与活动记录） */
    private Long existingCustomerId;
    private String customerName;
    private String customerType;
    private String industry;
    private String source;
    private String customerTags;
    private Long ownerId;
    private String ownerName;
    private String phone;
    private String email;
    private String website;
    private String province;
    private String city;
    private String address;
    private String creditCode;
    private String remark;
    private Boolean createOpportunity;
    private String opportunityName;
    private java.math.BigDecimal expectedAmount;
    @com.fasterxml.jackson.annotation.JsonFormat(pattern = "yyyy-MM-dd")
    private java.time.LocalDate expectedSignDate;
}
