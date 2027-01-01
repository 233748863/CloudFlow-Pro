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
 * OA 知识文档划词批注讨论实体。
 */
@Data
@TableName("oa_kb_page_comment")
public class OaKbPageComment implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long commentId;

    private Long tenantId;

    private Long pageId;

    private Long parentCommentId;

    private String blockId;

    private String quoteText;

    private String content;

    private String mentionUserIds;

    private Integer resolvedFlag;

    private Long resolvedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime resolvedTime;

    private Long authorId;

    private String authorName;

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
