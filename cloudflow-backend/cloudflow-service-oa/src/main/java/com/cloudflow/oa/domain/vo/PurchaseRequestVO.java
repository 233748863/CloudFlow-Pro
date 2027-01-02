package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.BizPurchaseRequest;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 行政采购申请主单视图对象
 */
@Data
public class PurchaseRequestVO {

    private Long id;
    private Long tenantId;
    private String instanceId;
    private Long userId;
    private String userName;
    private String purchaseNo;
    private Long supplierId;
    private String supplierName;
    private String supplierContact;
    private String supplierPhone;
    private String supplierBank;
    private String supplierAccount;
    private BigDecimal totalAmount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expectedDate;

    private String reason;
    private String status;
    private String paymentStatus;
    private Long paymentRequestId;
    private String attachmentUrl;
    private Long deptId;
    private String deptName;
    private Long projectId;
    private String projectName;
    private Long customerId;
    private String customerName;
    private String budgetSubjectCode;
    private String budgetSubjectName;
    @JsonIgnore
    private Integer deleted;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private List<PurchaseItemVO> items;
    private Long rfqId;
    private String currency;
    private String threeWayMatchStatus;

    public static PurchaseRequestVO from(BizPurchaseRequest entity) {
        if (entity == null) {
            return null;
        }
        PurchaseRequestVO vo = new PurchaseRequestVO();
        BeanUtils.copyProperties(entity, vo, "items");
        return vo;
    }
}
