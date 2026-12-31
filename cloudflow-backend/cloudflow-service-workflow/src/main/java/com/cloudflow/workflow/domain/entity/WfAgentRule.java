package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_agent_rule")
public class WfAgentRule implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String ruleId;
    private Long tenantId;
    private Long principalUserId;
    private String principalUserName;
    private Long agentUserId;
    private String agentUserName;
    private String agentMode;
    private String definitionIdsJson;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String reason;
    private String status;
    @Version
    private Integer lockVersion;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
