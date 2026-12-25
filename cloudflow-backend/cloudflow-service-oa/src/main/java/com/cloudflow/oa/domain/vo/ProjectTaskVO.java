package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaProjectTask;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ProjectTaskVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long taskId;
    private Long tenantId;
    private Long projectId;
    private Long parentTaskId;
    private String levelPath;
    private String taskNo;
    private String subject;
    private Long taskTypeId;
    private Integer isGroupFlag;
    private Integer isMilestoneFlag;
    private String status;
    private Integer priority;
    private Long assigneeId;
    private String assigneeName;
    private BigDecimal taskWeight;
    private BigDecimal progress;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedStart;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedEnd;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime baselineStart;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime baselineEnd;
    private BigDecimal plannedHours;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualStart;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualEnd;
    private BigDecimal openingActualHours;
    private BigDecimal actualHours;
    private Integer sortNo;
    private String description;
    private Integer deleted;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ProjectTaskVO from(OaProjectTask entity) {
        if (entity == null) {
            return null;
        }
        ProjectTaskVO vo = new ProjectTaskVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
