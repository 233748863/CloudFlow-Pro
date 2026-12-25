package com.cloudflow.hr.domain.vo.inner;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * HR 供 CRM 内部查询的薪资周期强类型视图对象。
 */
@Data
public class InnerCrmPayrollPeriodVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long periodId;
    private String periodCode;
    private String periodName;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;
    private String status;
}
