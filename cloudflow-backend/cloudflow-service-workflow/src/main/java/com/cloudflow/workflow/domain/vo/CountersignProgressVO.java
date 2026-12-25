package com.cloudflow.workflow.domain.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 会签进度强类型视图对象（替代 弱类型 Map）。
 */
@Data
public class CountersignProgressVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String countersignId;
    private String nodeKey;
    private String nodeName;
    private String signType;
    private Integer passPercent;
    private BigDecimal passWeight;
    private BigDecimal totalWeight;
    private BigDecimal approveWeight;
    private BigDecimal rejectWeight;
    private Integer totalCount;
    private Integer votedCount;
    private Integer approveCount;
    private Integer rejectCount;
    private Double approveRate;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime completeTime;
    private List<VoteItemVO> votes;

    @Data
    public static class VoteItemVO implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long voterId;
        private String voterName;
        private String voteResult;
        private BigDecimal voteWeight;
        private String comment;
        private LocalDateTime voteTime;
    }
}
