package com.cloudflow.oa.domain.vo;

import java.math.BigDecimal;
import lombok.Data;

@Data
public class InnerOaPaymentSourceVO {
    private Long paymentId;
    private Long userId;
    private String payeeName;
    private String sourceBizType;
    private Long sourceBizId;
    private BigDecimal amount;
    private String status;
    private Integer deleted;
}
