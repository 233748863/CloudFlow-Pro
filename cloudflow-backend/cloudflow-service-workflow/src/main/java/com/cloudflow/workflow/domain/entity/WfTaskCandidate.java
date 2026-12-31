package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_task_candidate")
public class WfTaskCandidate implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String candidateId;
    private Long tenantId;
    private String instanceId;
    private String taskId;
    private String nodeKey;
    private String source;
    private Long userId;
    private String userName;
    private String status;
    private LocalDateTime claimTime;
    @Version
    private Integer lockVersion;
    private LocalDateTime createTime;
}
