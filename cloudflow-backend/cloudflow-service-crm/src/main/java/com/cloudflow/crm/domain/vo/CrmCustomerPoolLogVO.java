package com.cloudflow.crm.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CrmCustomerPoolLogVO {
    private Long logId;
    private Long customerId;
    private String customerName;
    private String actionType;
    private Long fromOwnerId;
    private String fromOwnerName;
    private Long toOwnerId;
    private String toOwnerName;
    private Long ruleId;
    private String reason;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
