package com.cloudflow.crm.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CrmPriceBookEntryVO {
    private Long entryId;
    private Long priceBookId;
    private Long productId;
    private String productNo;
    private String productCode;
    private String productName;
    private BigDecimal listPrice;
    private BigDecimal minDiscountRate;
    private String currency;
    private String status;
    private String remark;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
