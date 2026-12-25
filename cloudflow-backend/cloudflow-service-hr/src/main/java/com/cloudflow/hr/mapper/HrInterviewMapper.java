package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.dto.recruitment.HrRecruitmentCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrInterview;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrInterviewMapper extends BaseMapper<HrInterview> {

    List<HrInterview> selectListByCondition(@Param("tenantId") Long tenantId,
                                            @Param("query") HrRecruitmentCommonQueryDTO query);

    HrInterview selectScopedById(@Param("tenantId") Long tenantId, @Param("id") Long id);
}
