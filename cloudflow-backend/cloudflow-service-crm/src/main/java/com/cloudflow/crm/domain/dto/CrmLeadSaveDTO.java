package com.cloudflow.crm.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CrmLeadSaveDTO {
    private Long leadId;
    private String leadNo;
    private String leadName;
    private String companyName;
    private String contactName;
    private String mobile;
    private String phone;
    private String email;
    private String source;
    private String industry;
    private String status;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextFollowUpTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastFollowUpTime;
    private String remark;
    private BigDecimal annualRevenue;
    private BigDecimal estimatedAmount;
    private String employeeScale;
    private String marketSegment;
    private Long territoryId;
    private String jobTitle;
    private String website;
    private Long campaignId;
    private Integer unsubscribeFlag;
    private Integer leadScore;
    private Integer score;
    private Integer version;
}
