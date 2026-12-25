package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_performance_result")
public class HrPerformanceResult implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long objectiveId;

    private Long assignmentId;

    private Long employeeId;

    private BigDecimal score;

    private String grade;

    private String summary;

    private String status;

    private LocalDateTime createTime;

    @Version
    private Integer version;

    private LocalDateTime updateTime;
}
