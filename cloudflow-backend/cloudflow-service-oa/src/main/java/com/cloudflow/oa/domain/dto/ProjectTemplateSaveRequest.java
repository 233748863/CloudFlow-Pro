package com.cloudflow.oa.domain.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
public class ProjectTemplateSaveRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private ProjectTemplateRequest template;
    private List<ProjectTemplateTaskRequest> tasks;

    public ProjectTemplateSaveDTO toDto() {
        ProjectTemplateSaveDTO dto = new ProjectTemplateSaveDTO();
        dto.setTemplate(this.template == null ? null : this.template.toEntity());
        dto.setTasks(this.tasks == null ? null : this.tasks.stream().map(ProjectTemplateTaskRequest::toEntity).toList());
        return dto;
    }
}
