package com.cloudflow.oa.kb.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Redis 编辑软锁状态 VO。
 */
@Data
public class KbEditLockVO {

    private Long pageId;

    private Boolean locked;

    private Boolean ownedByCurrentUser;

    private Long editorUserId;

    private String editorUserName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireAt;

    private Long ttlSeconds;

    private Boolean degraded;
}
