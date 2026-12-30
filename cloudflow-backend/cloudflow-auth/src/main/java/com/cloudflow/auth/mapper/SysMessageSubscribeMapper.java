package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysMessageSubscribe;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Mapper
public interface SysMessageSubscribeMapper extends BaseMapper<SysMessageSubscribe> {

    SysMessageSubscribe selectByUserCategoryChannel(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            @Param("messageCategory") String messageCategory,
            @Param("channelType") String channelType);

    List<SysMessageSubscribe> selectByTenantAndUserId(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId);

    int updateMineSubscription(
            @Param("subscribeId") Long subscribeId,
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            @Param("enabledFlag") Integer enabledFlag,
            @Param("quietStart") LocalTime quietStart,
            @Param("quietEnd") LocalTime quietEnd,
            @Param("updateTime") LocalDateTime updateTime,
            @Param("updateBy") String updateBy);
}
