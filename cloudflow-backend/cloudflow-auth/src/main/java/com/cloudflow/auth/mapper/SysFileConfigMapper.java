package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysFileConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysFileConfigMapper extends BaseMapper<SysFileConfig> {
    Page<SysFileConfig> selectConfigPage(Page<SysFileConfig> page, @Param("tenantId") Long tenantId);
    @InterceptorIgnore(tenantLine = "true")
    List<SysFileConfig> selectEnabledMasters(@Param("tenantId") Long tenantId);
    long countCode(@Param("tenantId") Long tenantId, @Param("configCode") String configCode, @Param("configId") Long configId);
    Long lockTenant(@Param("tenantId") Long tenantId);
    int clearMaster(@Param("tenantId") Long tenantId, @Param("configId") Long configId);

    @InterceptorIgnore(tenantLine = "true")
    List<SysFileConfig> selectAllEnabled();

    SysFileConfig selectByIdAndTenant(@Param("configId") Long configId, @Param("tenantId") Long tenantId);

    @InterceptorIgnore(tenantLine = "true")
    SysFileConfig selectByIdForStorage(@Param("configId") Long configId, @Param("tenantId") Long tenantId);
}
