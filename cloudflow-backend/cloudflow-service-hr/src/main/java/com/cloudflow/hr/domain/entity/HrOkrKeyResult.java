package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("hr_okr_key_result")
public class HrOkrKeyResult implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long krId;
    private Long tenantId;
    private Long objectiveId;
    private String title;
    private String metricUnit;
    private BigDecimal startValue;
    private BigDecimal targetValue;
    private BigDecimal currentValue;
    private BigDecimal weightPct;
    private BigDecimal progressPct;
    private Long ownerId;
    private String ownerName;
    private String lastCheckinNote;
    private LocalDateTime lastCheckinTime;
    private Integer deleted;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
