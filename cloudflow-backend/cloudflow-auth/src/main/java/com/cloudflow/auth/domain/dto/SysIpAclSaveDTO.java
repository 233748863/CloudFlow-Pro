package com.cloudflow.auth.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SysIpAclSaveDTO {
    private Long id;
    private String ruleCode;
    private String ruleName;
    private String ipPattern;
    private String ruleType;
    private String mode;
    private Integer priority;
    private String status;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireAt;
    private String reason;
    private Integer version;
}
