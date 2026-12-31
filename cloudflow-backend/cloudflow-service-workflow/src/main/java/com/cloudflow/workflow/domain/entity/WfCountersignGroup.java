package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_countersign_group")
public class WfCountersignGroup implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String groupId;
    private Long tenantId;
    private String instanceId;
    private String nodeKey;
    private String nodeName;
    private String signMode;
    private Integer passPercent;
    private Integer totalCount;
    private Integer votedCount;
    private Integer approveCount;
    private Integer rejectCount;
    private BigDecimal totalWeight;
    private BigDecimal approveWeight;
    private BigDecimal rejectWeight;
    private BigDecimal passWeight;
    private String assigneeOrderJson;
    private Integer currentIndex;
    private String status;
    private LocalDateTime completeTime;
    @Version
    private Integer lockVersion;
    private LocalDateTime createTime;
}
