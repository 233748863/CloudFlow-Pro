package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.oa.domain.OaBudgetLedger;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;

@Mapper
public interface OaBudgetLedgerMapper extends BaseMapper<OaBudgetLedger> {

    Page<OaBudgetLedger> selectPageByDataScope(Page<OaBudgetLedger> page,
                                               @Param("query") OaBudgetLedger query,
                                               @Param("dataScope") DataScope dataScope);

    long countByUniqueClaim(@Param("tenantId") Long tenantId,
                            @Param("targetType") String targetType,
                            @Param("targetId") Long targetId,
                            @Param("operationType") String operationType,
                            @Param("businessType") String businessType,
                            @Param("businessId") Long businessId,
                            @Param("subjectCode") String subjectCode);

    long countByBusinessOperation(@Param("tenantId") Long tenantId,
                                  @Param("businessType") String businessType,
                                  @Param("businessId") Long businessId,
                                  @Param("operationType") String operationType);

    int updateAvailableAfter(@Param("ledgerId") Long ledgerId,
                             @Param("availableAfter") BigDecimal availableAfter);
}
