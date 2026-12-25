package com.cloudflow.crm.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class CrmQuoteSaveDTO {
    private Long quoteId;
    private String quoteNo;
    private Long customerId;
    private String customerName;
    private Long opportunityId;
    private String opportunityName;
    private Long priceBookId;
    private String quoteName;
    private BigDecimal totalAmount;
    private BigDecimal taxAmount;
    private String currency;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validUntil;
    private Long ownerId;
    private String ownerName;
    private Long contractId;
    private String contractNo;
    private String attachmentUrl;
    private String remark;
    private List<CrmQuoteLineDTO> quoteLines;
    private List<CrmQuoteLineDTO> lines;
    private String status;
    private Integer version;
}
