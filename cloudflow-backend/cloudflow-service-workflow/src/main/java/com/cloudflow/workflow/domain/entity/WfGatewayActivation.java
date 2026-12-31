package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_gateway_activation")
public class WfGatewayActivation implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String activationId;
    private Long tenantId;
    private String instanceId;
    private String gatewayId;
    private String joinNodeKey;
    private String joinType;
    private String activatedBranchesJson;
    private Integer expectedCount;
    private String parentContextJson;
    private String status;
    private LocalDateTime releasedAt;
    @Version
    private Integer lockVersion;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
