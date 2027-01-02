package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("hr_lms_course")
public class HrLmsCourse implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long courseId;
    private Long tenantId;
    private String courseCode;
    private String title;
    private String category;
    private String instructor;
    private Integer durationMinutes;
    private Integer passScore;
    private Integer mandatoryFlag;
    private String contentMarkdown;
    private String quizJson;
    private String status;
    private Integer deleted;
    @Version
    private Integer version;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
