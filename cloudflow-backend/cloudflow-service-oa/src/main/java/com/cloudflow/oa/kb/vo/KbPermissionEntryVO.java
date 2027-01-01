package com.cloudflow.oa.kb.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 空间/页面权限配置条目 VO。
 */
@Data
public class KbPermissionEntryVO {

    private Long id;

    private String subjectType;

    private Long subjectId;

    private String subjectName;

    private String roleLevel;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
