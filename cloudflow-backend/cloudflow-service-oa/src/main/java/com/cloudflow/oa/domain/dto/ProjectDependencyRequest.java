package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaProjectDependency;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;

@Data
public class ProjectDependencyRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long dependencyId;
    private Long tenantId;
    private Long projectId;
    private Long predecessorTaskId;
    private Long successorTaskId;
    private String dependencyType;
    private Integer lagDays;
    private String remark;
    private Integer version;

    public OaProjectDependency toEntity() {
        OaProjectDependency entity = new OaProjectDependency();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
