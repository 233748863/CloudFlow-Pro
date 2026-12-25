package com.cloudflow.oa.domain.vo.inner;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * OA 供 CRM 内部查询的发票核销记录强类型视图对象。
 */
@Data
public class InnerCrmWriteoffVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long writeoffId;
    private Long invoiceId;
    private String businessType;
    private Long businessId;
    private BigDecimal amount;
    private String status;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate writeoffDate;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime writeoffTime;
}
