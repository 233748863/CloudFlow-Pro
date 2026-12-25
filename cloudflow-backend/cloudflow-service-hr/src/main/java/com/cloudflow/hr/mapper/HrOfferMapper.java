package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.dto.recruitment.HrRecruitmentCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrOffer;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrOfferMapper extends BaseMapper<HrOffer> {

    HrOffer lockOffer(@Param("tenantId") Long tenantId, @Param("offerId") Long offerId);

    List<HrOffer> selectListByCondition(@Param("tenantId") Long tenantId,
                                        @Param("query") HrRecruitmentCommonQueryDTO query);

    HrOffer selectScopedById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    int decisionMatches(@Param("tenantId") Long tenantId,
                        @Param("offerId") Long offerId,
                        @Param("instanceId") String instanceId,
                        @Param("status") String status,
                        @Param("actor") Long actor);
}
