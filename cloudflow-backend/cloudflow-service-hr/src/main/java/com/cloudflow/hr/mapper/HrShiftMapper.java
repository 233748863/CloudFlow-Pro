package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrShift;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrShiftMapper extends BaseMapper<HrShift> {

    List<HrShift> selectListByKeyword(@Param("tenantId") Long tenantId,
                                      @Param("keyword") String keyword);
}
