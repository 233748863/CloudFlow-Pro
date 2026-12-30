package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrJobLevel;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrJobLevelMapper extends BaseMapper<HrJobLevel> {

    HrJobLevel selectScopedById(@Param("tenantId") Long tenantId,
                                @Param("id") Long id);

    List<HrJobLevel> selectFiltered(@Param("tenantId") Long tenantId,
                                    @Param("keyword") String keyword,
                                    @Param("levelSeries") String levelSeries,
                                    @Param("status") Integer status);
}
