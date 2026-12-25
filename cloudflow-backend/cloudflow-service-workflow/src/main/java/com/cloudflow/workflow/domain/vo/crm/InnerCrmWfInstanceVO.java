package com.cloudflow.workflow.domain.vo.crm;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 供 CRM 内部调用的流程实例视图。
 */
@Data
public class InnerCrmWfInstanceVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String instanceId;
    private String definitionId;
    private String processDefKey;
    private String businessKey;
    private String title;
    private String processNo;
    private Long startUserId;
    private String startUserName;
    private String status;
    private String variables;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}
