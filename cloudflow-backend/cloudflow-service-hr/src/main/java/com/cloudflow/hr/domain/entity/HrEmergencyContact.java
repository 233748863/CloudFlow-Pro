package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.cloudflow.common.encrypt.annotation.EncryptField;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_emergency_contact")
public class HrEmergencyContact implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long employeeId;

    private String contactName;

    private String relationship;

    @EncryptField
    private String phone;

    @EncryptField
    private String address;

    private Integer priority;

    private Integer deleted;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
