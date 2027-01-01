package com.cloudflow.oa.kb.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 供 CRM 客服工单检索的标准话术片段 VO。
 */
@Data
public class KbSnippetVO {

    private Long pageId;

    private Long spaceId;

    private String spaceName;

    private String title;

    private String summary;

    private String snippet;

    private String contentPlain;

    private Integer currentVersionNo;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime publishTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
