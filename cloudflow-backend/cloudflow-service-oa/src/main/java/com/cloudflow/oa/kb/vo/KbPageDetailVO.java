package com.cloudflow.oa.kb.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 知识页面详情聚合 VO（含正文、权限、编辑锁、反向链接、批注讨论与签收状态）。
 */
@Data
public class KbPageDetailVO {

    private Long pageId;

    private Long spaceId;

    private String spaceName;

    private Long parentPageId;

    private String treePath;

    private Long legacyDocId;

    private String title;

    private String summary;

    private String contentJson;

    private String contentHtml;

    private String contentPlain;

    private String permissionMode;

    private String effectiveRole;

    private Integer mandatoryReadFlag;

    private String mandatoryScopeType;

    private List<Long> mandatoryScopeIds = new ArrayList<>();

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime readDeadline;

    private Integer crmSnippetFlag;

    private Integer externalVisibleFlag;

    private String status;

    private Integer sortNo;

    private Integer currentVersionNo;

    private Long authorId;

    private String authorName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime publishTime;

    private Integer version;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private KbEditLockVO editLock;

    private KbReadReceiptVO myReceipt;

    private List<KbPageLinkVO> outboundLinks = new ArrayList<>();

    private List<KbPageLinkVO> backlinks = new ArrayList<>();

    private List<KbPageCommentVO> comments = new ArrayList<>();

    private Integer unresolvedCommentCount;
}
