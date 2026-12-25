package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_work_injury")
public class HrWorkInjury implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String injuryNo;

    private Long employeeId;

    private Long deptId;

    private LocalDateTime occurredAt;

    private String location;

    private String eventDescription;

    private String injuryPart;

    private String injuryLevel;

    private String status;

    private String processInstanceId;

    private LocalDateTime determinedAt;

    private Integer determinedGrade;

    private LocalDateTime closedAt;

    private String closeReason;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    @Version
    private Integer version;
}
