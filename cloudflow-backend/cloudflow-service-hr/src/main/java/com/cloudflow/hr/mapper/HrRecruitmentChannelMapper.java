package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.dto.recruitment.HrRecruitmentCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrRecruitmentChannel;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrRecruitmentChannelMapper extends BaseMapper<HrRecruitmentChannel> {

    List<HrRecruitmentChannel> selectListByCondition(@Param("tenantId") Long tenantId,
                                                     @Param("query") HrRecruitmentCommonQueryDTO query);

    HrRecruitmentChannel selectScopedById(@Param("tenantId") Long tenantId, @Param("id") Long id);
}
