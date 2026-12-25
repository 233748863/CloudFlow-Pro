package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaProjectTemplate;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;

@Data
public class ProjectTemplateRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long templateId;
    private Long tenantId;
    private String templateCode;
    private String templateName;
    private String projectType;
    private String description;
    private String status;
    private Integer version;

    public OaProjectTemplate toEntity() {
        OaProjectTemplate entity = new OaProjectTemplate();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
