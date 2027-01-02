package com.cloudflow.crm.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class CrmQuoteVO {
    private Long quoteId;
    private String instanceId;
    private String quoteNo;
    private Long parentQuoteId;
    private Integer revisionNo;
    private Integer customerSignedFlag;
    private String customerSignedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime customerSignedTime;
    private Long customerId;
    private String customerName;
    private Long opportunityId;
    private String opportunityName;
    private Long priceBookId;
    private String quoteName;
    private BigDecimal totalAmount;
    private BigDecimal taxAmount;
    private String currency;
    private Boolean currencyLocked;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validUntil;
    private Long ownerId;
    private String ownerName;
    private Long contractId;
    private String contractNo;
    private String attachmentUrl;
    private String remark;
    private List<CrmQuoteLineVO> quoteLines;
    private List<CrmQuoteLineVO> lines;
    private String status;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
