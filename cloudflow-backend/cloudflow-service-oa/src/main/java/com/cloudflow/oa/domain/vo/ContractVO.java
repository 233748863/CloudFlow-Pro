package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaContract;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class ContractVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long contractId;
    private Long tenantId;
    private String contractNo;
    private String contractName;
    private String counterpartyName;
    private String contractType;
    private BigDecimal amount;
    private String currency;
    private Boolean currencyLocked;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
    private Long projectId;
    private String projectName;
    private Long customerId;
    private String customerName;
    private String budgetSubjectCode;
    private String budgetSubjectName;
    private String invoiceStatus;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;
    private String attachmentUrl;
    private String archiveAttachmentUrl;
    private String instanceId;
    private Long sealApplicationId;
    private String status;
    private String riskLevel;
    private String remark;
    private String sourceType;
    private Long sourceId;
    private Integer sourceVersion;
    private Integer opportunityVersion;
    private Long templateId;
    private Integer deleted;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
    private Long supplierId;
    private Integer requiresFulfilmentFlag;
    private String fulfilmentStatus;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate fulfilmentDeadline;
    private Integer fulfilledTermCount;
    private Integer totalTermCount;
    private BigDecimal fulfilmentProgress;
    private Integer signedFlag;
    private String signMethod;
    private Long ourSigneeId;
    private String ourSigneeName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime ourSignTime;
    private String ourSignIp;
    private String counterpartySignee;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime counterpartySignTime;
    private String signPlace;
    private String signRemark;
    private String signedFileUrl;
    private String esignProvider;
    private String esignTransactionId;
    private String esignDocHash;
    private String portalTermIds;
    private String portalMilestoneIds;
    private String portalPaymentScheduleIds;

    public static ContractVO from(OaContract entity) {
        if (entity == null) {
            return null;
        }
        ContractVO vo = new ContractVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
