package com.cloudflow.crm.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CrmLeadVO {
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
    private Long convertedCustomerId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime convertedTime;
    private String remark;
    private Long qualifiedBy;
    private String qualifiedByName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime qualifiedTime;
    private String disqualifyReason;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal annualRevenue;
    private BigDecimal estimatedAmount;
    private String employeeScale;
    private String marketSegment;
    private Long territoryId;
    private String jobTitle;
    private String website;
    private Long campaignId;
    private Integer unsubscribeFlag;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime unsubscribeTime;
    private Integer leadScore;
    private Integer score;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime scoreUpdatedTime;
    private Integer version;
    private Boolean canViewPlaintext;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
