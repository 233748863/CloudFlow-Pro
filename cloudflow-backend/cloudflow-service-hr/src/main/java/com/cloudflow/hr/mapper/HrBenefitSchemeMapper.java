package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrBenefitScheme;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrBenefitSchemeMapper extends BaseMapper<HrBenefitScheme> {

    List<HrBenefitScheme> selectSchemeList(@Param("tenantId") Long tenantId,
                                           @Param("keyword") String keyword,
                                           @Param("status") Integer status);
}
