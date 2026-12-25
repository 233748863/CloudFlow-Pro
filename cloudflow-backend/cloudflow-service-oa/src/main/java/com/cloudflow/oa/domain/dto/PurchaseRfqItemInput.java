package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaPurchaseRfqItem;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;

/**
 * 采购询价单明细请求参数
 */
@Data
public class PurchaseRfqItemInput {

    private Long itemId;
    private Long rfqId;
    private Long consumableId;
    private Integer sortNo;
    private String itemName;
    private String spec;
    private String unit;
    private Integer quantity;
    private BigDecimal expectedPrice;
    private String brandRequirement;
    private String technicalRequirement;
    private String remark;

    public OaPurchaseRfqItem toEntity() {
        OaPurchaseRfqItem entity = new OaPurchaseRfqItem();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
