package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_headcount")
public class HrHeadcount implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String targetType;

    private Long targetId;

    private String targetName;

    private Integer approvedCount;

    private Integer actualCount;

    private Integer vacancyCount;

    private LocalDate effectiveDate;

    private LocalDate expiryDate;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
