package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrAppraisalKra;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrAppraisalKraMapper extends BaseMapper<HrAppraisalKra> {

    int deleteByCycle(@Param("tenantId") Long tenantId,
                      @Param("cycleId") Long cycleId);

    List<HrAppraisalKra> selectByCycleOrderAsc(@Param("tenantId") Long tenantId,
                                               @Param("cycleId") Long cycleId);
}
