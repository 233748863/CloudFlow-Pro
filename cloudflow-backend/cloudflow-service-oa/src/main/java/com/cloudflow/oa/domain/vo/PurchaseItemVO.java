package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.BizPurchaseItem;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;

/**
 * 行政采购申请明细视图对象
 */
@Data
public class PurchaseItemVO {

    private Long id;
    private Long tenantId;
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

    public static PurchaseItemVO from(BizPurchaseItem entity) {
        if (entity == null) {
            return null;
        }
        PurchaseItemVO vo = new PurchaseItemVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
