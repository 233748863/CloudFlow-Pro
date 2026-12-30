package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPositionFamily;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrPositionFamilyMapper extends BaseMapper<HrPositionFamily> {

    HrPositionFamily selectScopedById(@Param("tenantId") Long tenantId,
                                      @Param("id") Long id);

    List<HrPositionFamily> selectFiltered(@Param("tenantId") Long tenantId,
                                          @Param("keyword") String keyword,
                                          @Param("status") Integer status);
}
