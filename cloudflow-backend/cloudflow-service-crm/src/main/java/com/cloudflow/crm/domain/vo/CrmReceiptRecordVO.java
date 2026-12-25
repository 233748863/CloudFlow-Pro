package com.cloudflow.crm.domain.vo;

import com.cloudflow.crm.domain.CrmReceiptRecord;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class CrmReceiptRecordVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long receiptId;
    private Long tenantId;
    private Long receivableId;
    private Long customerId;
    private Long contractId;
    private String receiptNo;
    private BigDecimal amount;
    private BigDecimal receiptAmount;
    private String currency;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate receiptDate;
    private String paymentMethod;
    private String voucherNo;
    private Long invoiceId;
    private String status;
    private Long ownerId;
    private String ownerName;
    private String remark;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    public static CrmReceiptRecordVO from(CrmReceiptRecord entity) {
        if (entity == null) {
            return null;
        }
        CrmReceiptRecordVO vo = new CrmReceiptRecordVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setReceiptAmount(entity.getAmount());
        return vo;
    }
}
