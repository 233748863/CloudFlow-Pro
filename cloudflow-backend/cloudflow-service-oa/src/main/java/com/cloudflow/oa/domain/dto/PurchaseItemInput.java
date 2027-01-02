package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.BizPurchaseItem;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;

/**
 * 采购申请明细请求参数
 */
@Data
public class PurchaseItemInput {

    private Long id;
    private Long purchaseId;
    private String itemType;
    private Long consumableId;
    private String consumableName;
    private String model;
    private String spec;
    private String unit;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal amount;
    private Integer receivedQuantity;
    private String budgetSubjectCode;
    private String budgetSubjectName;
    private Long rfqItemId;

    public BizPurchaseItem toEntity() {
        BizPurchaseItem entity = new BizPurchaseItem();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
