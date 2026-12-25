package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

@Data
@TableName(value = "hr_exam_paper", autoResultMap = true)
public class HrExamPaper implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long courseId;

    private String paperName;

    private BigDecimal totalScore;

    private BigDecimal passScore;

    private Integer durationMinutes;

    private Integer questionCount;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<Long> questionIds;

    private String generateMode;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> config;

    private String status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    @Version
    private Integer version;
}
