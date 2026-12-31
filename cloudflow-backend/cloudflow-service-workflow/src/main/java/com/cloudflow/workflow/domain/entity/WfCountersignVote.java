package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_countersign_vote")
public class WfCountersignVote implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String voteId;
    private Long tenantId;
    private String groupId;
    private String taskId;
    private Long voterId;
    private String voterName;
    private String voteResult;
    private BigDecimal voteWeight;
    private String comment;
    private LocalDateTime voteTime;
}
