package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("hr_lms_enrollment")
public class HrLmsEnrollment implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long enrollmentId;
    private Long tenantId;
    private Long courseId;
    private Long employeeId;
    private String employeeName;
    private Integer progressPct;
    private Integer examScore;
    private Integer passedFlag;
    private Integer attemptCount;
    private Integer tabSwitchCount;
    private String status;
    private LocalDateTime completedTime;
    private Integer deleted;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
