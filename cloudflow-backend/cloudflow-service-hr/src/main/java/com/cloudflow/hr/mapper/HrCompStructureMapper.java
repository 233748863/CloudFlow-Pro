package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrCompStructure;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrCompStructureMapper extends BaseMapper<HrCompStructure> {

    List<HrCompStructure> selectStructureList(@Param("tenantId") Long tenantId,
                                              @Param("keyword") String keyword,
                                              @Param("status") Integer status);
}
