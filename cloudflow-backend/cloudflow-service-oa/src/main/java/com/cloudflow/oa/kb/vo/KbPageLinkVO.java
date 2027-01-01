package com.cloudflow.oa.kb.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档双向引用链接（正向引用 / 反向链接）条目 VO。
 */
@Data
public class KbPageLinkVO {

    private Long pageId;

    private Long spaceId;

    private String spaceName;

    private String title;

    private String linkLabel;

    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
