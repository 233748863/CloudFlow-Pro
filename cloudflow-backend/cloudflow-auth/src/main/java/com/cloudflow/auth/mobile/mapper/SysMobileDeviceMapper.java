package com.cloudflow.auth.mobile.mapper;

import com.cloudflow.auth.mobile.entity.SysMobileDevice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 独立移动 App 设备与推送令牌 Mapper（SQL 全部位于 XML）。
 */
@Mapper
public interface SysMobileDeviceMapper {

    SysMobileDevice selectByTenantUserDevice(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            @Param("deviceId") String deviceId);

    List<SysMobileDevice> selectActiveByUser(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId);

    int insertDevice(SysMobileDevice device);

    int updateDevice(SysMobileDevice device);

    int deactivateDevice(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            @Param("deviceId") String deviceId,
            @Param("updateBy") String updateBy,
            @Param("updateTime") LocalDateTime updateTime);
}
