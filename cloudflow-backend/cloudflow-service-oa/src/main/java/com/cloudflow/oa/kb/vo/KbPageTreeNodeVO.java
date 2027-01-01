package com.cloudflow.oa.kb.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 知识空间无限层级文档树节点 VO。
 */
@Data
public class KbPageTreeNodeVO {

    private Long pageId;

    private Long spaceId;

    private Long parentPageId;

    private String treePath;

    private String title;

    private String status;

    private String permissionMode;

    private Integer mandatoryReadFlag;

    private Integer crmSnippetFlag;

    private Integer sortNo;

    private Integer currentVersionNo;

    private String effectiveRole;

    private String ackStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private List<KbPageTreeNodeVO> children = new ArrayList<>();
}
