package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_alert")
public class WfAlert implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long alertId;
    private Long tenantId;
    private String alertCategory;
    private String alertCode;
    private String severity;
    private String instanceId;
    private String taskId;
    private String processKey;
    private String processName;
    private String nodeKey;
    private String nodeName;
    private String businessModule;
    private String businessType;
    private Long businessId;
    private Long assigneeId;
    private String assigneeName;
    private Integer levelNo;
    private String summary;
    private String diagnosticJson;
    private String dedupKey;
    private Integer resolvedFlag;
    private Long resolvedBy;
    private String resolvedByName;
    private String resolveAction;
    private String resolveNote;
    private LocalDateTime alertTime;
    private LocalDateTime resolvedAt;
    @Version
    private Integer lockVersion;
}
