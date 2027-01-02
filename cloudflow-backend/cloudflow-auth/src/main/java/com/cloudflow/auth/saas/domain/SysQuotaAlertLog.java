package com.cloudflow.auth.saas.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("sys_quota_alert_log")
public class SysQuotaAlertLog implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long alertId;
    private Long tenantId;
    private String periodMonth;
    private String metricCode;
    private Integer thresholdLevel;
    private Long usageValue;
    private Long quotaLimit;
    private String actionTaken;
    private LocalDateTime notifiedTime;
}
