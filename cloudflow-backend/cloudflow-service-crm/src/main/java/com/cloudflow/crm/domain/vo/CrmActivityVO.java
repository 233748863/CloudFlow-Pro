package com.cloudflow.crm.domain.vo;

import com.cloudflow.crm.domain.CrmActivity;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class CrmActivityVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long activityId;
    private Long tenantId;
    private String activityNo;
    private String activityType;
    private String subject;
    private String description;
    private String status;
    private String priority;
    private String direction;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
    private Integer allDayFlag;
    private Integer durationMinutes;
    private String bizType;
    private Long bizId;
    private Long customerId;
    private String customerName;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String location;
    private String joinUrl;
    private String meetingPlatform;
    private String resultSummary;
    private String nextAction;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime completeTime;
    private Integer overdueFlag;
    private String attachmentUrl;
    private Integer internalOnly;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static CrmActivityVO from(CrmActivity entity) {
        if (entity == null) {
            return null;
        }
        CrmActivityVO vo = new CrmActivityVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
