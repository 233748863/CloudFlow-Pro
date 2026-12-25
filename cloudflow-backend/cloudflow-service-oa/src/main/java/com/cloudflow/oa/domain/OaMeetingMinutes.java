package com.cloudflow.oa.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA-P1-2 会议纪要。
 */
@Data
@TableName("oa_meeting_minutes")
public class OaMeetingMinutes implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private String meetingTitle;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime meetingTime;

    private String roomId;
    private String location;
    private Long organizerId;
    private String organizerName;
    /** 关联的日程事件ID（会议室预约） */
    private Long scheduleEventId;
    /** 富文本 HTML 正文 */
    private String minutesContent;
    /** 决议项 JSON 字符串: [{title,owner,deadline,workTaskId}] */
    private String decisions;
    private String attachmentUrl;
    /** DRAFT / CONFIRMED */
    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime confirmedTime;

    /** 参会人数（列表聚合查询回填，避免 N+1） */
    @TableField(exist = false)
    private Integer attendeeCount;

    private Integer deleted;

    @Version
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
