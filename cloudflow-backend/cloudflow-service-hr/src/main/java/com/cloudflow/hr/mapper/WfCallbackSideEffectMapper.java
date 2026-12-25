package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.WfCallbackSideEffect;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfCallbackSideEffectMapper extends BaseMapper<WfCallbackSideEffect> {

    long countByEffectKey(@Param("tenantId") Long tenantId,
                          @Param("businessType") String businessType,
                          @Param("businessId") Long businessId,
                          @Param("processInstanceId") String processInstanceId,
                          @Param("effectKey") String effectKey);
}
