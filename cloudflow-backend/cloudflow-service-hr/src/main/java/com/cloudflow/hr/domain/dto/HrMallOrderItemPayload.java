package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrMallOrderItemPayload {

    private Long id;

    private Long tenantId;
    private Long orderId;
    private Long itemId;
    private String itemNo;
    private String coverImage;
    private String itemName;
    private Integer pointPrice;
    private Integer quantity;
    private Integer subtotal;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
}
