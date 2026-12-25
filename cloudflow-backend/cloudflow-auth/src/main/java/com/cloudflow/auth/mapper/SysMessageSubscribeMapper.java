package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysMessageSubscribe;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SysMessageSubscribeMapper extends BaseMapper<SysMessageSubscribe> {

    SysMessageSubscribe selectByUserCategoryChannel(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            @Param("messageCategory") String messageCategory,
            @Param("channelType") String channelType);
}
