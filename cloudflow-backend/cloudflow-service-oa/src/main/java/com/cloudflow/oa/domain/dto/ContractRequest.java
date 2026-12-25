package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaContract;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ContractRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long contractId;
    private Long tenantId;
    private String contractNo;
    private String contractName;
    private String counterpartyName;
    private String contractType;
    private BigDecimal amount;
    private String currency;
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
    private Integer version;
    private Long supplierId;
    private Integer requiresFulfilmentFlag;
    private String fulfilmentStatus;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate fulfilmentDeadline;

    public OaContract toEntity() {
        OaContract entity = new OaContract();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
