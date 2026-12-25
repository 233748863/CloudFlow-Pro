package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.SysAnnouncement;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 公告视图对象
 */
@Data
public class AnnouncementVO {

    private Long announcementId;
    private String title;
    private String content;
    private String type;
    private String scopeType;
    private String scopeValue;
    private String status;
    private String priority;
    private Long senderId;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private Integer version;
    private Integer isTop;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime publishTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireTime;

    @JsonProperty("isRead")
    private Boolean isRead;

    public static AnnouncementVO from(SysAnnouncement entity) {
        if (entity == null) {
            return null;
        }
        AnnouncementVO vo = new AnnouncementVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
