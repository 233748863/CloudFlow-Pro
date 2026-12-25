package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.SysAnnouncement;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 公告发布/编辑请求
 */
@Data
public class AnnouncementRequest {

    private Long announcementId;
    private String title;
    private String content;
    private String type;
    private String scopeType;
    private String scopeValue;
    private String priority;
    private Integer isTop;
    private Integer version;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireTime;

    public SysAnnouncement toEntity() {
        SysAnnouncement entity = new SysAnnouncement();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
