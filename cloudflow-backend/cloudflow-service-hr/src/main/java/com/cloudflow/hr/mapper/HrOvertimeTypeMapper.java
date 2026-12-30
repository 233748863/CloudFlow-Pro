package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrOvertimeType;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrOvertimeTypeMapper extends BaseMapper<HrOvertimeType> {

    HrOvertimeType selectScopedById(@Param("tenantId") Long tenantId,
                                    @Param("id") Long id);

    List<HrOvertimeType> selectActiveByTenant(@Param("tenantId") Long tenantId);
}
