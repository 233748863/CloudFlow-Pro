package com.cloudflow.oa.kb.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 强制必读签收进度统计与明细 VO。
 */
@Data
public class KbMandatoryStatsVO {

    private Long pageId;

    private Integer pageVersionNo;

    private Integer mandatoryReadFlag;

    private String mandatoryScopeType;

    private List<Long> mandatoryScopeIds = new ArrayList<>();

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime readDeadline;

    private Integer totalCount;

    private Integer ackCount;

    private Integer pendingCount;

    private BigDecimal ackRatePercent;

    private List<KbReadReceiptVO> acknowledgedList = new ArrayList<>();

    private List<KbReadReceiptVO> pendingList = new ArrayList<>();
}
