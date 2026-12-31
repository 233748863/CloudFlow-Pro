package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_instance_link")
public class WfInstanceLink implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String sourceInstanceId;
    private String sourceProcessKey;
    private String sourceFieldId;
    private String targetInstanceId;
    private String targetProcessKey;
    private Integer exclusiveLockFlag;
    private String exclusiveLockKey;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
