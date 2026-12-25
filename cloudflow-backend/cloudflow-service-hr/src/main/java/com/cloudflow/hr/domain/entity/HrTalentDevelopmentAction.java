package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_talent_development_action")
public class HrTalentDevelopmentAction implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long employeeId;

    private Long sourceReviewId;

    private Long sourcePoolId;

    private String actionType;

    private String actionName;

    private Long mentorId;

    private Long ownerId;

    private LocalDate startDate;

    private LocalDate endDate;

    private Long trainingSessionId;

    private String status;

    private BigDecimal evaluationScore;

    private String evaluationNotes;

    private String description;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    @Version
    private Integer version;
}
