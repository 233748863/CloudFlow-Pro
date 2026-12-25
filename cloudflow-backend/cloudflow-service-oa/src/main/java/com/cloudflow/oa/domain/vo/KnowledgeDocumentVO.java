package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.KnowledgeDocument;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 知识库文档视图对象
 */
@Data
public class KnowledgeDocumentVO {

    private Long documentId;
    private Long tenantId;
    private String instanceId;
    private String title;
    private String category;
    private String summary;
    private String content;
    private String attachmentUrl;
    private String scopeType;
    private String scopeValue;
    private String status;
    private Integer externalVisibleFlag;
    private Long externalVersionId;
    private String externalAttachmentFileIds;
    private Long submitterId;
    private String submitterName;
    private Long deptId;
    private String deptName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submitTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime publishTime;

    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    @JsonProperty("isRead")
    private Boolean isRead;

    private Integer readCount;

    public static KnowledgeDocumentVO from(KnowledgeDocument entity) {
        if (entity == null) {
            return null;
        }
        KnowledgeDocumentVO vo = new KnowledgeDocumentVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
