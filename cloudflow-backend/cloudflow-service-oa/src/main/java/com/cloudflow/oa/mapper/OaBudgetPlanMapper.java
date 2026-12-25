package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.oa.domain.OaBudgetPlan;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Mapper
public interface OaBudgetPlanMapper extends BaseMapper<OaBudgetPlan> {

    Page<OaBudgetPlan> selectPageByDataScope(Page<OaBudgetPlan> page,
                                             @Param("query") OaBudgetPlan query,
                                             @Param("dataScope") DataScope dataScope);

    OaBudgetPlan selectByIdWithDataScope(@Param("budgetId") Long budgetId,
                                         @Param("dataScope") DataScope dataScope);

    OaBudgetPlan selectEffectiveBudget(@Param("targetType") String targetType,
                                       @Param("targetId") Long targetId);

    int updateComputedAmounts(@Param("budgetId") Long budgetId,
                              @Param("totalAmount") BigDecimal totalAmount,
                              @Param("reservedAmount") BigDecimal reservedAmount,
                              @Param("actualAmount") BigDecimal actualAmount,
                              @Param("availableAmount") BigDecimal availableAmount,
                              @Param("updateBy") String updateBy,
                              @Param("updateTime") LocalDateTime updateTime);

    int bindInstance(@Param("budgetId") Long budgetId,
                     @Param("reservation") String reservation,
                     @Param("instanceId") String instanceId,
                     @Param("updateTime") LocalDateTime updateTime);

    int updateStatusByInstance(@Param("budgetId") Long budgetId,
                               @Param("instanceId") String instanceId,
                               @Param("status") String status,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);
}
