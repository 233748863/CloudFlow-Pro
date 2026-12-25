package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class HrTrainingCertificateTemplatePayload {

    private Long id;

    private Long tenantId;
    private String templateCode;
    private String templateName;
    private String backgroundUrl;

    private List<Map<String, Object>> fields;

    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
