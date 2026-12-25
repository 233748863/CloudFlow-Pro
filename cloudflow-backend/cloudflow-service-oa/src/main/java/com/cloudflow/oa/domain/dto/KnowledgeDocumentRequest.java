package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.KnowledgeDocument;
import lombok.Data;
import org.springframework.beans.BeanUtils;

/**
 * 知识库文档新建/编辑请求
 */
@Data
public class KnowledgeDocumentRequest {

    private Long documentId;
    private String title;
    private String category;
    private String summary;
    private String content;
    private String attachmentUrl;
    private String scopeType;
    private String scopeValue;
    private Integer version;

    public KnowledgeDocument toEntity() {
        KnowledgeDocument entity = new KnowledgeDocument();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
