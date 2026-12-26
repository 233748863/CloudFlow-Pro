package com.cloudflow.oa.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class OaContractTeam implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long teamId;
    private Long tenantId;
    private String bizType;
    private Long bizId;
    private Integer teamVersion;
    private Integer currentFlag;
    private Long salesUserId;
    private String salesUserName;
    private Long deptId;
    private String roleType;
    private BigDecimal allocatedPercentage;
    private BigDecimal allocatedAmount;
    private BigDecimal commissionRate;
    private BigDecimal commissionAmount;
    private String remark;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
