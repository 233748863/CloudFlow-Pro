package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class HrTalentCalibrationSessionPayload {

    private Long id;

    private Long tenantId;
    private Long reviewId;
    private String sessionNo;
    private String sessionName;
    private LocalDateTime scheduledAt;
    private String location;
    private Long facilitatorId;

    private List<Long> participants;

    private String agenda;
    private String minutes;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
