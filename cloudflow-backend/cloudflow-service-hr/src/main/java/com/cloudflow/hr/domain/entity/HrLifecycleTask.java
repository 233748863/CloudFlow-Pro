package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_lifecycle_task")
public class HrLifecycleTask implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long applicationId;

    private String taskName;

    private String taskType;

    private Long ownerId;

    private LocalDate dueDate;

    private String status;

    private String remark;

    private LocalDateTime completedTime;

    private LocalDateTime createTime;

    @Version
    private Integer version;

    private LocalDateTime updateTime;
}
