package com.cloudflow.oa.kb.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 文档划词批注与讨论串 VO。
 */
@Data
public class KbPageCommentVO {

    private Long commentId;

    private Long pageId;

    private Long parentCommentId;

    private String blockId;

    private String quoteText;

    private String content;

    private List<Long> mentionUserIds = new ArrayList<>();

    private Integer resolvedFlag;

    private Long resolvedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime resolvedTime;

    private Long authorId;

    private String authorName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private List<KbPageCommentVO> replies = new ArrayList<>();
}
