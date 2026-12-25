package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrCompComponent;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

public interface HrCompComponentMapper extends BaseMapper<HrCompComponent> {

    List<HrCompComponent> selectComponentList(@Param("tenantId") Long tenantId,
                                              @Param("keyword") String keyword,
                                              @Param("status") Integer status);

    List<HrCompComponent> selectByCodesOrIds(@Param("tenantId") Long tenantId,
                                             @Param("codes") Collection<String> codes,
                                             @Param("ids") Collection<Long> ids);

    List<HrCompComponent> selectActiveByIdsOrderAsc(@Param("tenantId") Long tenantId,
                                                    @Param("ids") Collection<Long> ids);
}
