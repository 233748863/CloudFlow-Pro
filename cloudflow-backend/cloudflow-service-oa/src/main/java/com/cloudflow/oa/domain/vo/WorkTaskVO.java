package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.WorkTask;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class WorkTaskVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long taskId;
    private String title;
    private String description;
    private Long assigneeId;
    private Long ownerId;
    private Long deptId;
    private Long projectId;
    private Long milestoneId;
    private String wbsCode;
    private Integer priority;
    private String status;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dueDate;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedStartTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedEndTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime baselineStartTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime baselineEndTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualStartTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualEndTime;
    private BigDecimal progress;
    private BigDecimal estimatedHours;
    private BigDecimal actualHours;
    private String tags;
    private Long parentId;
    private Integer sortOrder;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
    private Integer deleted;
    private Integer version;
    private Long tenantId;

    public static WorkTaskVO from(WorkTask entity) {
        if (entity == null) {
            return null;
        }
        WorkTaskVO vo = new WorkTaskVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
