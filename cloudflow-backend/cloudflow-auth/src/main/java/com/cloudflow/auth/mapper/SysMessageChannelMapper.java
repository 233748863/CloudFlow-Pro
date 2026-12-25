package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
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
}
