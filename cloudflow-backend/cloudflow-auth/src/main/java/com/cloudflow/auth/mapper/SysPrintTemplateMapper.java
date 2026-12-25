package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysPrintTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SysPrintTemplateMapper extends BaseMapper<SysPrintTemplate> {

    long countCode(@Param("tenantId") Long tenantId, @Param("code") String code, @Param("id") Long id);

    /** 锁住已有租户行，空模板集合也能串行化默认模板切换。 */
    Long lockTenant(@Param("tenantId") Long tenantId);

    int clearOtherDefaults(@Param("tenantId") Long tenantId,
                           @Param("bizType") String bizType,
                           @Param("templateId") Long templateId,
                           @Param("operator") String operator);
}
