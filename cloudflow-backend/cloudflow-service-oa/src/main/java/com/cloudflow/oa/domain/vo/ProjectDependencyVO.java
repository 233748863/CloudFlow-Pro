package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaProjectDependency;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class ProjectDependencyVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long dependencyId;
    private Long tenantId;
    private Long projectId;
    private Long predecessorTaskId;
    private Long successorTaskId;
    private String dependencyType;
    private Integer lagDays;
    private String remark;
    private Integer deleted;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ProjectDependencyVO from(OaProjectDependency entity) {
        if (entity == null) {
            return null;
        }
        ProjectDependencyVO vo = new ProjectDependencyVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
