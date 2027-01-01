package com.cloudflow.oa.kb.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA 知识空间层级文档页实体。
 */
@Data
@TableName("oa_kb_page")
public class OaKbPage implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long pageId;

    private Long tenantId;

    private Long spaceId;

    private Long parentPageId;

    private String treePath;

    private Long legacyDocId;

    private String title;

    private String summary;

    private String contentJson;

    private String contentHtml;

    private String contentPlain;

    private String permissionMode;

    private Integer mandatoryReadFlag;

    private String mandatoryScopeType;

    private String mandatoryScopeIds;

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

    private Integer deleted;

    @Version
    private Integer version;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
