package com.cloudflow.crm.domain.vo;

import com.cloudflow.crm.domain.CrmRenewal;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class CrmRenewalVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long renewalId;
    private Long tenantId;
    private String instanceId;
    private String renewalNo;
    private Long customerId;
    private String customerName;
    private Long contractId;
    private String contractNo;
    private String renewalName;
    private BigDecimal renewalAmount;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expectedSignDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate currentExpireDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate nextExpireDate;
    private Long ownerId;
    private String ownerName;
    private Long renewedOpportunityId;
    private Long renewedContractId;
    private String summary;
    private String remark;
    private String status;
    private String riskLevel;
    private String riskReason;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static CrmRenewalVO from(CrmRenewal entity) {
        if (entity == null) {
            return null;
        }
        CrmRenewalVO vo = new CrmRenewalVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
