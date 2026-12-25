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
@TableName("hr_performance_assignment")
public class HrPerformanceAssignment implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long objectiveId;

    private Long parentId;

    private String assigneeType;

    private Long assigneeId;

    private String assigneeName;

    private BigDecimal targetValue;

    private BigDecimal actualValue;

    private BigDecimal weight;

    private String status;

    private LocalDateTime createTime;

    @Version
    private Integer version;

    private LocalDateTime updateTime;

    private Long cycleId;
}
