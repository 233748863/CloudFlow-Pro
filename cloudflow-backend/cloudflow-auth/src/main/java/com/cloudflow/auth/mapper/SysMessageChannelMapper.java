package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysMessageChannel;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysMessageChannelMapper extends BaseMapper<SysMessageChannel> {

    List<SysMessageChannel> selectEnabledChannels(
            @Param("tenantId") Long tenantId,
            @Param("channelType") String channelType);

    List<SysMessageChannel> selectEnabledImplementedChannels(
            @Param("tenantId") Long tenantId,
            @Param("channelType") String channelType);

    SysMessageChannel selectEnabledByIdAndType(
            @Param("tenantId") Long tenantId,
            @Param("channelId") Long channelId,
            @Param("channelType") String channelType);

    long countEnabledImplemented(
            @Param("tenantId") Long tenantId,
            @Param("channelType") String channelType);

    Page<SysMessageChannel> selectChannelPage(
            Page<SysMessageChannel> page,
            @Param("tenantId") Long tenantId,
            @Param("channelType") String channelType,
            @Param("status") String status);

    SysMessageChannel selectByIdAndTenant(
            @Param("tenantId") Long tenantId,
            @Param("channelId") Long channelId);

    int updateOwnedChannel(
            @Param("tenantId") Long tenantId,
            @Param("channel") SysMessageChannel channel);

    int softDeleteByIdTenantAndVersion(
            @Param("tenantId") Long tenantId,
            @Param("channelId") Long channelId,
            @Param("version") Integer version);
}
