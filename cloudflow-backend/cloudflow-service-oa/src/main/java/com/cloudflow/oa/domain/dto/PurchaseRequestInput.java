package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.BizPurchaseItem;
import com.cloudflow.oa.domain.BizPurchaseRequest;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 采购申请新建/编辑请求参数
 */
@Data
public class PurchaseRequestInput {

    private Long id;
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
    private String attachmentUrl;
    private Long deptId;
    private String deptName;
    private Long projectId;
    private String projectName;
    private Long customerId;
    private String customerName;
    private String budgetSubjectCode;
    private String budgetSubjectName;
    private Integer version;
    private List<PurchaseItemInput> items;
    private Long rfqId;
    private String currency;

    public BizPurchaseRequest toEntity() {
        BizPurchaseRequest entity = new BizPurchaseRequest();
        BeanUtils.copyProperties(this, entity, "items");
        return entity;
    }

    public List<BizPurchaseItem> toItemEntities() {
        return items == null ? List.of() : items.stream().map(PurchaseItemInput::toEntity).toList();
    }
}
