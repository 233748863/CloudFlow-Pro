package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaPurchaseRfqItem;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 采购询价单明细视图对象
 */
@Data
public class PurchaseRfqItemVO {

    private Long itemId;
    private Long tenantId;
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
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static PurchaseRfqItemVO from(OaPurchaseRfqItem entity) {
        if (entity == null) {
            return null;
        }
        PurchaseRfqItemVO vo = new PurchaseRfqItemVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
