package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrAdvanceRepayment;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrAdvanceRepaymentMapper extends BaseMapper<HrAdvanceRepayment> {

    HrAdvanceRepayment selectScopedById(@Param("tenantId") Long tenantId,
                                        @Param("id") Long id);

    HrAdvanceRepayment selectBySourceEventKey(@Param("tenantId") Long tenantId,
                                              @Param("sourceEventKey") String sourceEventKey);

    HrAdvanceRepayment selectByReversalOfId(@Param("tenantId") Long tenantId,
                                            @Param("reversalOfId") Long reversalOfId);

    List<HrAdvanceRepayment> selectByAdvanceOrderAsc(@Param("tenantId") Long tenantId,
                                                     @Param("advanceId") Long advanceId);

    List<HrAdvanceRepayment> selectBySalarySlipOrderAdvanceAsc(@Param("tenantId") Long tenantId,
                                                               @Param("salarySlipId") Long salarySlipId);

    Page<HrAdvanceRepayment> selectPageByAdvanceOrderDesc(Page<HrAdvanceRepayment> page,
                                                          @Param("tenantId") Long tenantId,
                                                          @Param("advanceId") Long advanceId);
}
