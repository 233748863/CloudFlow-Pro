package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_instance")
public class WfInstance implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String instanceId;
    private Long tenantId;
    private String definitionId;
    private String definitionVersionId;
    private String processKey;
    private String processName;
    private String formId;
    private Integer formVersionNo;
    private String processNo;
    private String title;
    private String businessType;
    private Long businessId;
    private String businessNo;
    private String businessKey;
    private String callbackStreamKey;
    private String priority;
    private String status;
    private String currentNodeKeys;
    private String currentNodeNames;
    private Long startUserId;
    private String startUserName;
    private Long startDeptId;
    private Integer starterLeft;
    private String formDataJson;
    private String businessVarsJson;
    private String engineStateJson;
    private String governanceJson;
    private String parentInstanceId;
    private String parentNodeKey;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Long durationMs;
    private Integer nodeCount;
    private Integer taskCount;
    @Version
    private Integer lockVersion;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
