package com.cloudflow.crm.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CrmProductVO {
    private Long productId;
    private String productNo;
    private String productCode;
    private String productName;
    private String category;
    private String spec;
    private String unit;
    private BigDecimal standardPrice;
    private String currency;
    private String status;
    private Long ownerId;
    private String ownerName;
    private String remark;
    private String description;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
