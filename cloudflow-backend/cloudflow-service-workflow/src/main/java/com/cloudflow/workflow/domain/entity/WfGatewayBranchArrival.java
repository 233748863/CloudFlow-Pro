package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_gateway_branch_arrival")
public class WfGatewayBranchArrival implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String instanceId;
    private String gatewayId;
    private String activationId;
    private String branchKey;
    private LocalDateTime arrivedAt;
}
