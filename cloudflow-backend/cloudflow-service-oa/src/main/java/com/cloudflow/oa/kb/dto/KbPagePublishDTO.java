package com.cloudflow.oa.kb.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 发布知识页面与强制必读设置 DTO。
 */
@Data
public class KbPagePublishDTO {

    private Integer mandatoryReadFlag;

    private String mandatoryScopeType;

    private List<Long> mandatoryScopeIds;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime readDeadline;

    private Integer crmSnippetFlag;

    private Integer externalVisibleFlag;

    private Integer version;
}
