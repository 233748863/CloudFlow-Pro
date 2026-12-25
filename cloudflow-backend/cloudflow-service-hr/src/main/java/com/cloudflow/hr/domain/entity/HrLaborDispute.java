package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.cloudflow.common.encrypt.annotation.EncryptField;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_labor_dispute")
public class HrLaborDispute implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String disputeNo;

    private Long applicantEmployeeId;

    private String applicantExternalName;

    @EncryptField
    private String applicantExternalPhone;

    private String disputeType;

    private BigDecimal claimAmount;

    private String claimDescription;

    private String status;

    private String processInstanceId;

    private LocalDate openedAt;

    private LocalDate closedAt;

    @TableField("close_reason")
    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    @Version
    private Integer version;
}
