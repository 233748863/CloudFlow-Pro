package com.cloudflow.hr.domain.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * OA 出差审批通过/取消事件载荷。
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class OaBusinessTripSyncPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long tenantId;

    private Long tripId;

    private String tripNo;

    private Long userId;

    private String userName;

    private String startDate;

    private String endDate;

    private BigDecimal tripDays;

    private String destination;
}
