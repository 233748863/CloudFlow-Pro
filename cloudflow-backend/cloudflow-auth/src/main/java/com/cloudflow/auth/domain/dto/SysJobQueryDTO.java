package com.cloudflow.auth.domain.dto;

import lombok.Data;

/**
 * 定时任务查询入参。
 */
@Data
public class SysJobQueryDTO {
    private String jobName;
    private String jobGroup;
    private String serviceName;
    private String handlerName;
    private String status;
}
