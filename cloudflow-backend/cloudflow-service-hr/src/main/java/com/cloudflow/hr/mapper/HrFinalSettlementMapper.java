package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrFinalSettlement;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

public interface HrFinalSettlementMapper extends BaseMapper<HrFinalSettlement> {
    Long lock(@Param("tenantId") Long tenantId, @Param("identifier") Long identifier);
    int updateDraft(@Param("record") HrFinalSettlement record, @Param("expectedVersion") Integer expectedVersion);
    int updateApproval(@Param("record") HrFinalSettlement record, @Param("expectedVersion") Integer expectedVersion);
    int confirm(@Param("record") HrFinalSettlement record, @Param("expectedVersion") Integer expectedVersion);

    Page<HrFinalSettlement> selectIdPage(Page<HrFinalSettlement> page,
                                         @Param("tenantId") Long tenantId,
                                         @Param("employeeIds") Collection<Long> employeeIds,
                                         @Param("status") String status,
                                         @Param("keyword") String keyword);

    List<HrFinalSettlement> selectByIdsAndScope(@Param("tenantId") Long tenantId,
                                                @Param("employeeIds") Collection<Long> employeeIds,
                                                @Param("settlementIds") Collection<Long> settlementIds);

    HrFinalSettlement selectByReversalOfId(@Param("tenantId") Long tenantId,
                                           @Param("reversalOfId") Long reversalOfId);

    HrFinalSettlement selectByTenantAndId(@Param("tenantId") Long tenantId,
                                          @Param("settlementId") Long settlementId);
}
