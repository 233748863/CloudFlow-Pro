package com.cloudflow.oa.domain.vo.inner;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * OA 供 CRM 内部查询的合同强类型视图对象。
 */
@Data
public class InnerCrmContractVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long contractId;
    private Long tenantId;
    private String contractNo;
    private String contractName;
    private Long customerId;
    private String customerName;
    private String counterpartyName;
    private String contractType;
    private String sourceType;
    private Long sourceId;
    private String currency;
    private BigDecimal amount;
    private String status;
    private String riskLevel;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private Long projectId;
    private String projectName;
    private String invoiceStatus;
    private String instanceId;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate signDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;
    private Integer signedFlag;
    private Long ourSigneeId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime ourSignTime;
    private String counterpartySignee;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime counterpartySignTime;
    private String signedFileUrl;
    private Integer version;
}
