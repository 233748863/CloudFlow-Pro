package com.cloudflow.oa.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 供应商近期询价单摘要视图对象
 */
@Data
public class SupplierRfqSummaryVO {

    private Long rfqId;
    private String rfqNo;
    private String title;
    private String status;
    private String quoteStatus;
    private Boolean awarded;
    private BigDecimal awardedAmount;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate quoteDeadline;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime inviteTime;
}
