package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaProjectTemplateTask;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ProjectTemplateTaskVO implements Serializable {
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
    private Integer deleted;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ProjectTemplateTaskVO from(OaProjectTemplateTask entity) {
        if (entity == null) {
            return null;
        }
        ProjectTemplateTaskVO vo = new ProjectTemplateTaskVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
