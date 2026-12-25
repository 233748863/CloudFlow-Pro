package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaKnowledgeTemplate;
import lombok.Data;
import org.springframework.beans.BeanUtils;

/**
 * 知识库模板新建/编辑请求
 */
@Data
public class KnowledgeTemplateRequest {

    private Long id;
    private String templateCode;
    private String templateName;
    private String category;
    private String summary;
    private String content;
    private String coverUrl;
    private String status;
    private Integer version;

    public OaKnowledgeTemplate toEntity() {
        OaKnowledgeTemplate entity = new OaKnowledgeTemplate();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
