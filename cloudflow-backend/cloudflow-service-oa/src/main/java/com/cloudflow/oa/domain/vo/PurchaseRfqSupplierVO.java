package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaPurchaseRfqSupplier;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 采购询价邀请供应商视图对象
 */
@Data
public class PurchaseRfqSupplierVO {

    private Long rfqSupplierId;
    private Long tenantId;
    private Long rfqId;
    private Long supplierId;
    private String supplierName;
    private String contactName;
    private String contactEmail;
    private String contactPhone;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime inviteTime;

    private String inviteChannel;
    private String inviteDeliveryStatus;
    private Long inviteMessageRecordId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime inviteSentTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime respondTime;

    private String quoteStatus;
    private String declineReason;
    private String remark;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static PurchaseRfqSupplierVO from(OaPurchaseRfqSupplier entity) {
        if (entity == null) {
            return null;
        }
        PurchaseRfqSupplierVO vo = new PurchaseRfqSupplierVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
