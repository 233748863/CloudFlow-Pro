package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class HrCandidatePayload {

    private Long id;

    private Long tenantId;
    private String candidateNo;
    private Long requisitionId;
    private String name;
    private String gender;
    private String phone;
    private String email;
    private String source;
    private Long channelId;
    private String status;
    private String rejectReason;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    private List<String> resumeAttachmentUrls;
}
