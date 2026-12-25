package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaSupplierQuotationItem;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;

/**
 * 供应商报价单明细请求参数
 */
@Data
public class SupplierQuotationItemInput {

    private Long itemId;
    private Long quotationId;
    private Long rfqItemId;
    private Integer sortNo;
    private String itemName;
    private String spec;
    private String unit;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal discountRate;
    private BigDecimal taxRate;
    private BigDecimal lineAmount;
    private String brand;
    private String model;
    private Integer deliveryDays;
    private String remark;

    public OaSupplierQuotationItem toEntity() {
        OaSupplierQuotationItem entity = new OaSupplierQuotationItem();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
