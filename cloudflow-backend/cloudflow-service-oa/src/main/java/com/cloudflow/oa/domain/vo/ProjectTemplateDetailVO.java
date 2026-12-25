package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.dto.ProjectTemplateSaveDTO;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
public class ProjectTemplateDetailVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private ProjectTemplateVO template;
    private List<ProjectTemplateTaskVO> tasks;

    public static ProjectTemplateDetailVO from(ProjectTemplateSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        ProjectTemplateDetailVO vo = new ProjectTemplateDetailVO();
        vo.setTemplate(ProjectTemplateVO.from(dto.getTemplate()));
        vo.setTasks(dto.getTasks() == null ? List.of() : dto.getTasks().stream().map(ProjectTemplateTaskVO::from).toList());
        return vo;
    }
}
