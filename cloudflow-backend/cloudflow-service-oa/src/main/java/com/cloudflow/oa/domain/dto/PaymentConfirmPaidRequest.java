package com.cloudflow.oa.domain.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 确认打款请求参数（可选携带银行回单流水号与回单凭证附件）
 */
@Data
public class PaymentConfirmPaidRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 银行回单流水号 */
    private String bankSerialNo;

    /** 打款回单凭证URL（支持多附件逗号分隔） */
    private String receiptVoucherUrl;
}
