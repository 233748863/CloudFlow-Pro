package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.BizPaymentRequest;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 付款申请请求对象
 */
@Data
public class PaymentRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long userId;
    private String userName;
    private String paymentNo;
    private String payeeName;
    private String payeeAccount;
    private String payeeBank;
    private BigDecimal amount;
    private String sourceBizType;
    private String sourceBizId;
    private String paymentType;
    private String reason;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expectedDate;
    private String attachmentUrl;
    private String status;
    private Long deptId;
    private String deptName;
    private Long projectId;
    private String projectName;
    private Long customerId;
    private String customerName;
    private String budgetSubjectCode;
    private String budgetSubjectName;
    private String invoiceStatus;
    private Integer version;

    public BizPaymentRequest toEntity() {
        BizPaymentRequest entity = new BizPaymentRequest();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
