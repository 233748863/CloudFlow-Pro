package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPerfEvaluatorResponse;
import org.apache.ibatis.annotations.Param;

public interface HrPerfEvaluatorResponseMapper extends BaseMapper<HrPerfEvaluatorResponse> {

    HrPerfEvaluatorResponse selectByEvaluatorId(@Param("tenantId") Long tenantId,
                                                @Param("evaluatorId") Long evaluatorId);
}
