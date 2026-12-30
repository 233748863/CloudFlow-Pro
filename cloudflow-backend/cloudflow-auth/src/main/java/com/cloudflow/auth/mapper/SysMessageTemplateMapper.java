package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysMessageTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysMessageTemplateMapper extends BaseMapper<SysMessageTemplate> {

    Page<SysMessageTemplate> selectTemplatePage(
            Page<SysMessageTemplate> page,
            @Param("tenantId") Long tenantId,
            @Param("templateCode") String templateCode,
            @Param("channelType") String channelType,
            @Param("status") String status);

    SysMessageTemplate selectEnabledByCodeAndChannel(
            @Param("tenantId") Long tenantId,
            @Param("templateCode") String templateCode,
            @Param("channelType") String channelType);

    Long countEnabledByCodeAndChannel(
            @Param("tenantId") Long tenantId,
            @Param("templateCode") String templateCode,
            @Param("channelType") String channelType);

    SysMessageTemplate selectEnabledByModuleAndCode(
            @Param("tenantId") Long tenantId,
            @Param("bizModule") String bizModule,
            @Param("templateCode") String templateCode,
            @Param("channelType") String channelType);

    List<SysMessageTemplate> selectEnabledNonForceByModule(
            @Param("tenantId") Long tenantId,
            @Param("bizModule") String bizModule,
            @Param("channelType") String channelType);

    SysMessageTemplate selectByIdAndTenant(
            @Param("tenantId") Long tenantId,
            @Param("templateId") Long templateId);
}
