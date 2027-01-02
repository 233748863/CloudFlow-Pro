package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("hr_okr_objective")
public class HrOkrObjective implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long objectiveId;
    private Long tenantId;
    private String cycleName;
    private String levelType;
    private Long parentObjectiveId;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String title;
    private String description;
    private BigDecimal progressPct;
    private Integer confidenceScore;
    private String status;
    private Integer deleted;
    @Version
    private Integer version;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
