package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaProjectTemplateTask;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
public class ProjectTemplateTaskRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long templateTaskId;
    private Long tenantId;
    private Long templateId;
    private Long parentTemplateTaskId;
    private String levelPath;
    private String taskNo;
    private String subject;
    private Long taskTypeId;
    private Integer isMilestoneFlag;
    private BigDecimal taskWeight;
    private BigDecimal plannedHours;
    private Integer startOffsetDays;
    private Integer durationDays;
    private String assigneeRole;
    private Integer sortNo;

    public OaProjectTemplateTask toEntity() {
        OaProjectTemplateTask entity = new OaProjectTemplateTask();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
