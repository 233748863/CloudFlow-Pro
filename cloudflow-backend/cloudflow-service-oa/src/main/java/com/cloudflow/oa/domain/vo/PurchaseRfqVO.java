package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaPurchaseRfq;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 采购询价单视图对象
 */
@Data
public class PurchaseRfqVO {

    private Long rfqId;
    private Long tenantId;
    private String rfqNo;
    private String title;
    private Long purchaseRequestId;
    private Long deptId;
    private String deptName;
    private Long projectId;
    private String projectName;
    private Long ownerId;
    private String ownerName;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate quoteDeadline;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expectedDeliveryDate;

    private String deliveryAddress;
    private String paymentTerms;
    private String termsContent;
    private Integer invitedCount;
    private Integer respondedCount;
    private String status;
    private Long awardedSupplierId;
    private String awardedSupplierName;
    private Long awardedQuotationId;
    private BigDecimal awardedAmount;
    private String awardReason;
    private Long awardBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime awardTime;

    private String instanceId;
    private String attachmentUrl;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static PurchaseRfqVO from(OaPurchaseRfq entity) {
        if (entity == null) {
            return null;
        }
        PurchaseRfqVO vo = new PurchaseRfqVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
