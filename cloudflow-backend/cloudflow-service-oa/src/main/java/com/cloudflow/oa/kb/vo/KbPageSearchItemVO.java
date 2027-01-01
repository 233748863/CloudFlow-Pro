package com.cloudflow.oa.kb.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识空间文档检索与 [[ 引用候选条目 VO。
 */
@Data
public class KbPageSearchItemVO {

    private Long pageId;

    private Long spaceId;

    private String spaceName;

    private String title;

    private String summary;

    private String snippet;

    private String status;

    private Integer currentVersionNo;

    private String effectiveRole;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
