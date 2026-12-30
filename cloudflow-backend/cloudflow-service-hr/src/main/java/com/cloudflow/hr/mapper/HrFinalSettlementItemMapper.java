package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrFinalSettlementItem;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrFinalSettlementItemMapper extends BaseMapper<HrFinalSettlementItem> {
    Long lock(@Param("tenantId") Long tenantId, @Param("identifier") Long identifier);

    List<HrFinalSettlementItem> selectPostedBySource(@Param("tenantId") Long tenantId,
                                                     @Param("sourceBizType") String sourceBizType,
                                                     @Param("sourceBizId") String sourceBizId);

    List<HrFinalSettlementItem> selectBySettlementIdOrderItemIdAsc(@Param("tenantId") Long tenantId,
                                                                   @Param("settlementId") Long settlementId);
}
