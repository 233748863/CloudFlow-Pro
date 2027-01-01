package com.cloudflow.oa.kb.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识空间视图 VO。
 */
@Data
public class KbSpaceVO {

    private Long spaceId;

    private String spaceKey;

    private String spaceName;

    private String icon;

    private String description;

    private String visibilityMode;

    private Long ownerId;

    private String ownerName;

    private Integer sortNo;

    private String status;

    private String effectiveRole;

    private Integer pageCount;

    private Integer pendingMandatoryCount;

    private Integer version;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
