package com.cloudflow.crm.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class CrmSalesStageVO {
    private Long stageId;
    private String stageCode;
    private String stageName;
    private Integer sortNo;
    private BigDecimal defaultWinRate;
    private Integer allowSkipFlag;
    private List<String> requiredFields;
    private Integer requiredActivityFlag;
    private Integer overdueDays;
    private Integer isWonFlag;
    private Integer isLostFlag;
    private String status;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
