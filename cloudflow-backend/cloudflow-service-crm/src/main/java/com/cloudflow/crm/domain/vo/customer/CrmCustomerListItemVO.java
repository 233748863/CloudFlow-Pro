package com.cloudflow.crm.domain.vo.customer;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * CRM 客户高密度表格行聚合 VO（单条 XML SQL 带出负责人、区域、联系人数、商机、回款与信用状态）
 */
@Data
public class CrmCustomerListItemVO implements Serializable {
    private static final long serialVersionUID = 1L;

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
    private String deptName;
    private Long territoryId;
    private String territoryName;
    private String phone;
    private String province;
    private String city;
    private String healthLevel;
    private String healthReason;
    private String status;
    private String poolFlag;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime pooledTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastFollowUpTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextFollowUpTime;
    private Integer contactCount;
    private Integer openOpportunityCount;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal openOpportunityAmount;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal outstandingReceivableAmount;
    private Integer overdueReceivableCount;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal creditLimit;
    private String creditStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
