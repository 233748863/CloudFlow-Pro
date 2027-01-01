package com.cloudflow.hr.payrollaudit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPayrollBatch;
import com.cloudflow.hr.payrollaudit.entity.HrPayrollVarianceAudit;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 发薪前环比差异审计主表 Mapper。
 */
public interface HrPayrollVarianceAuditMapper extends BaseMapper<HrPayrollVarianceAudit> {

    HrPayrollVarianceAudit selectByBatchId(@Param("tenantId") Long tenantId,
                                           @Param("batchId") Long batchId);

    List<HrPayrollVarianceAudit> selectByBatchIds(@Param("tenantId") Long tenantId,
                                                  @Param("batchIds") Collection<Long> batchIds);

    HrPayrollBatch selectLatestBaselineBatch(@Param("tenantId") Long tenantId,
                                             @Param("currentBatchId") Long currentBatchId,
                                             @Param("currentPeriodEndDate") LocalDate currentPeriodEndDate,
                                             @Param("currentPostingDate") LocalDate currentPostingDate);

    List<Long> selectDuplicatePeriodMonthEmployeeIds(@Param("tenantId") Long tenantId,
                                                     @Param("batchId") Long batchId,
                                                     @Param("periodMonth") String periodMonth,
                                                     @Param("employeeIds") Collection<Long> employeeIds);

    int updateAuditRecord(@Param("audit") HrPayrollVarianceAudit audit);

    int updateConfirmProgress(@Param("tenantId") Long tenantId,
                              @Param("auditId") Long auditId,
                              @Param("confirmedWarningCount") int confirmedWarningCount,
                              @Param("auditStatus") String auditStatus,
                              @Param("updateBy") String updateBy,
                              @Param("updateTime") LocalDateTime updateTime);
}
