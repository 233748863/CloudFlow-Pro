package com.cloudflow.hr.payrollaudit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.payrollaudit.entity.HrPayrollVarianceItem;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 发薪前逐人差异审计与确定性归因明细 Mapper。
 */
public interface HrPayrollVarianceItemMapper extends BaseMapper<HrPayrollVarianceItem> {

    List<HrPayrollVarianceItem> selectByAuditId(@Param("tenantId") Long tenantId,
                                                @Param("auditId") Long auditId,
                                                @Param("severity") String severity,
                                                @Param("unconfirmedOnly") Boolean unconfirmedOnly);

    HrPayrollVarianceItem selectByBatchAndItemId(@Param("tenantId") Long tenantId,
                                                 @Param("batchId") Long batchId,
                                                 @Param("itemId") Long itemId);

    List<HrPayrollVarianceItem> selectByBatchAndItemIds(@Param("tenantId") Long tenantId,
                                                        @Param("batchId") Long batchId,
                                                        @Param("itemIds") Collection<Long> itemIds);

    int deleteByAuditId(@Param("tenantId") Long tenantId,
                        @Param("auditId") Long auditId);

    int confirmItem(@Param("tenantId") Long tenantId,
                    @Param("batchId") Long batchId,
                    @Param("itemId") Long itemId,
                    @Param("confirmRemark") String confirmRemark,
                    @Param("confirmedBy") String confirmedBy,
                    @Param("confirmedTime") LocalDateTime confirmedTime,
                    @Param("updateBy") String updateBy,
                    @Param("updateTime") LocalDateTime updateTime);

    int confirmItemsBatch(@Param("tenantId") Long tenantId,
                          @Param("batchId") Long batchId,
                          @Param("itemIds") Collection<Long> itemIds,
                          @Param("confirmRemark") String confirmRemark,
                          @Param("confirmedBy") String confirmedBy,
                          @Param("confirmedTime") LocalDateTime confirmedTime,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);

    int countConfirmedWarnings(@Param("tenantId") Long tenantId,
                               @Param("auditId") Long auditId);
}
