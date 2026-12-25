package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaPurchaseRfq;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;

/**
 * 采购询价单主体请求参数
 */
@Data
public class PurchaseRfqInput {

    private Long rfqId;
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
    private String attachmentUrl;
    private Integer version;

    public OaPurchaseRfq toEntity() {
        OaPurchaseRfq entity = new OaPurchaseRfq();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
