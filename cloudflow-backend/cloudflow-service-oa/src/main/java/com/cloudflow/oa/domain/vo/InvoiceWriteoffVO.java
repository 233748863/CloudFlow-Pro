package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaInvoiceWriteoff;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 发票核销记录视图对象
 */
@Data
public class InvoiceWriteoffVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long writeoffId;
    private Long tenantId;
    private Long invoiceId;
    private Integer invoiceVersion;
    private String businessType;
    private Long businessId;
    private String businessNo;
    private BigDecimal writeoffAmount;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate writeoffDate;
    private String remark;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    public static InvoiceWriteoffVO from(OaInvoiceWriteoff entity) {
        if (entity == null) {
            return null;
        }
        InvoiceWriteoffVO vo = new InvoiceWriteoffVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
