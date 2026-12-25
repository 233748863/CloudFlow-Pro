package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName(value = "hr_recruitment_channel", autoResultMap = true)
public class HrRecruitmentChannel implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String channelCode;

    private String channelName;

    /** PORTAL / HEADHUNTER / REFERRAL / CAMPUS / SOCIAL / OTHER */
    private String channelType;

    private BigDecimal costAmount;

    private String costCurrency;

    private LocalDate contractStart;

    private LocalDate contractEnd;

    private String contactName;

    private String contactPhone;

    private String contactEmail;

    /** ACTIVE / EXPIRED / DISABLED */
    private String status;

    private String remark;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
