package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaSyncDevice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 同步设备 Mapper。
 */
@Mapper
public interface OaSyncDeviceMapper extends BaseMapper<OaSyncDevice> {

    OaSyncDevice selectByDeviceAndUser(@Param("deviceId") String deviceId,
                                       @Param("userId") Long userId,
                                       @Param("tenantId") Long tenantId);
}
