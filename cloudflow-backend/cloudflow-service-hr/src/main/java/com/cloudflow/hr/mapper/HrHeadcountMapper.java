package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrHeadcount;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HrHeadcountMapper extends BaseMapper<HrHeadcount> {

    HrHeadcount selectScopedById(@Param("tenantId") Long tenantId,
                                 @Param("id") Long id);

    List<HrHeadcount> selectFiltered(@Param("tenantId") Long tenantId,
                                     @Param("keyword") String keyword,
                                     @Param("targetType") String targetType,
                                     @Param("targetId") Long targetId);

    int adjustActualCount(@Param("tenantId") Long tenantId,
                          @Param("targetType") String targetType,
                          @Param("targetId") Long targetId,
                          @Param("delta") int delta,
                          @Param("updateTime") LocalDateTime updateTime);
}
