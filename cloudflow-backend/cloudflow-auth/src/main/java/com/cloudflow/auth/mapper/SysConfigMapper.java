package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 系统参数配置 Mapper 接口
 */
@Mapper
public interface SysConfigMapper extends BaseMapper<SysConfig> {

    Page<SysConfig> selectConfigPage(
            Page<SysConfig> page,
            @Param("configName") String configName,
            @Param("configKey") String configKey,
            @Param("configType") String configType);

    SysConfig selectByConfigKey(@Param("configKey") String configKey);

    long countByConfigKey(@Param("configKey") String configKey,
                          @Param("tenantId") Long tenantId,
                          @Param("excludeConfigId") Long excludeConfigId);
}
