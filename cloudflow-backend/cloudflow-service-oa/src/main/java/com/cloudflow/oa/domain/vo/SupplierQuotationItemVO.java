package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaSupplierQuotationItem;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 供应商报价单明细视图对象
 */
@Data
public class SupplierQuotationItemVO {

    private Long itemId;
    private Long tenantId;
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
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static SupplierQuotationItemVO from(OaSupplierQuotationItem entity) {
        if (entity == null) {
            return null;
        }
        SupplierQuotationItemVO vo = new SupplierQuotationItemVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
