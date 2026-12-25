package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaInvoiceWriteoff;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 发票核销请求对象
 */
@Data
public class InvoiceWriteoffRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long writeoffId;
    private Long invoiceId;
    private Integer invoiceVersion;
    private String businessType;
    private Long businessId;
    private String businessNo;
    private BigDecimal writeoffAmount;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate writeoffDate;
    private String remark;

    public OaInvoiceWriteoff toEntity() {
        OaInvoiceWriteoff entity = new OaInvoiceWriteoff();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
