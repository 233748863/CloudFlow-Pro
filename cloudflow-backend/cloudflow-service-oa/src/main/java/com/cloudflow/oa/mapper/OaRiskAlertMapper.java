package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.oa.domain.OaRiskAlert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

/**
 * 风险提醒 Mapper。
 */
@Mapper
public interface OaRiskAlertMapper extends BaseMapper<OaRiskAlert> {

    Page<OaRiskAlert> selectPageByDataScope(Page<OaRiskAlert> page,
                                            @Param("query") OaRiskAlert query,
                                            @Param("dataScope") DataScope dataScope);

    List<OaRiskAlert> selectListByBusiness(@Param("businessType") String businessType,
                                           @Param("businessId") Long businessId);

    long countActiveByCode(@Param("businessType") String businessType,
                           @Param("businessId") Long businessId,
                           @Param("riskCode") String riskCode);

    OaRiskAlert selectLatestActiveByCode(@Param("businessType") String businessType,
                                         @Param("businessId") Long businessId,
                                         @Param("riskCode") String riskCode);

    long countActiveByBusinessType(@Param("businessType") String businessType);

    List<OaRiskAlert> selectRecentByBusiness(@Param("businessType") String businessType,
                                             @Param("businessId") Long businessId,
                                             @Param("limit") int limit);

    long countByRiskStatus(@Param("riskStatus") String riskStatus);

    long countByRiskLevelAndStatuses(@Param("riskLevel") String riskLevel,
                                     @Param("statuses") Collection<String> statuses);

    long countByRiskSource(@Param("riskSource") String riskSource);

    long countByRiskCodeAndStatuses(@Param("riskCode") String riskCode,
                                    @Param("statuses") Collection<String> statuses);
}
