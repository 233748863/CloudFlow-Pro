package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_node_execution")
public class WfNodeExecution implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long executionId;
    private Long tenantId;
    private String instanceId;
    private String processKey;
    private String nodeKey;
    private String nodeName;
    private String nodeType;
    private Integer attemptNo;
    private String status;
    private Long executorId;
    private String executorName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Long durationMs;
    private Integer retryCount;
    private String errorMessage;
    private String metaJson;
    @Version
    private Integer lockVersion;
}
