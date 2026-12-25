package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaProjectTemplate;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class ProjectTemplateVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long templateId;
    private Long tenantId;
    private String templateCode;
    private String templateName;
    private String projectType;
    private String description;
    private String status;
    private Integer deleted;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ProjectTemplateVO from(OaProjectTemplate entity) {
        if (entity == null) {
            return null;
        }
        ProjectTemplateVO vo = new ProjectTemplateVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
