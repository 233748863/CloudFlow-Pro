package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrAppraisalResult;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrAppraisalResultMapper extends BaseMapper<HrAppraisalResult> {

    List<HrAppraisalResult> selectByCycle(@Param("tenantId") Long tenantId,
                                          @Param("cycleId") Long cycleId);
}
