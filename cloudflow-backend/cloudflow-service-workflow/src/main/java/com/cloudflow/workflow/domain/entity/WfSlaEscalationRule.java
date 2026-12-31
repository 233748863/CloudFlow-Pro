package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_sla_escalation_rule")
public class WfSlaEscalationRule implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String businessModule;
    private Integer levelNo;
    private Integer timeoutMinutes;
    private String actionType;
    private String actionTarget;
    private Integer enabled;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
