package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrPointTransaction;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

public interface HrPointTransactionMapper extends BaseMapper<HrPointTransaction> {

    IPage<HrPointTransaction> selectTransactionPage(Page<HrPointTransaction> page,
                                                    @Param("tenantId") Long tenantId,
                                                    @Param("accountId") Long accountId,
                                                    @Param("direction") String direction,
                                                    @Param("sourceType") String sourceType,
                                                    @Param("occurredFrom") LocalDateTime occurredFrom,
                                                    @Param("occurredTo") LocalDateTime occurredTo);

    Long selectExistingIdBySource(@Param("tenantId") Long tenantId,
                                  @Param("sourceType") String sourceType,
                                  @Param("sourceId") Long sourceId,
                                  @Param("direction") String direction);

    int updateBalanceAfter(@Param("tenantId") Long tenantId,
                           @Param("id") Long id,
                           @Param("balanceAfter") Integer balanceAfter,
                           @Param("updateBy") String updateBy,
                           @Param("updateTime") LocalDateTime updateTime);
}
