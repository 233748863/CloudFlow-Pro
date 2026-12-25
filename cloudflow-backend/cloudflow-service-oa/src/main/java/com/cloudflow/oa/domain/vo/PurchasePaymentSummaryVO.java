package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.BizPaymentRequest;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 采购生成的付款申请视图对象
 */
@Data
public class PurchasePaymentSummaryVO {

    private Long id;
    private Long tenantId;
    private String instanceId;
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
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static PurchasePaymentSummaryVO from(BizPaymentRequest entity) {
        if (entity == null) {
            return null;
        }
        PurchasePaymentSummaryVO vo = new PurchasePaymentSummaryVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
