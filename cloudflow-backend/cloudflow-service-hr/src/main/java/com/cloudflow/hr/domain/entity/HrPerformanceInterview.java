package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName(value = "hr_performance_interview", autoResultMap = true)
public class HrPerformanceInterview implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long objectiveId;

    private Long resultId;

    private Long evaluateeId;

    private String evaluateeName;

    private Long interviewerId;

    private String interviewerName;

    private Long hrObserverId;

    private String hrObserverName;

    private LocalDateTime interviewTime;

    private String location;

    private Integer durationMinutes;

    private String consensus;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private JsonNode improvementItems;

    private String employeeFeedback;

    private String managerComment;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private JsonNode attachmentUrls;

    private String status;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
