package com.cloudflow.hr.domain.vo.inner;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * HR 供 CRM 内部批量查询的薪资变动强类型视图对象。
 */
@Data
public class InnerCrmCompChangeVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long changeId;
    private Long employeeId;
    private String sourceBizType;
    private String sourceBizId;
    private Long payrollPeriodId;
    private String payrollPeriodName;
    private Long salaryComponentId;
    @JsonIgnore
    @EncryptField
    private String changeAmountText;
    private BigDecimal changeAmount;
    private String status;
    private Integer deleted;
    private String payrollState;
    private String auditJson;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
