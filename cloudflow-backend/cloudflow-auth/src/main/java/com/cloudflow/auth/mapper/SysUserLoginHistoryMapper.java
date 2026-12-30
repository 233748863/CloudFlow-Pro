package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysUserLoginHistory;
import com.cloudflow.auth.domain.vo.LogTrendPointVO;
import com.cloudflow.auth.domain.vo.SysLoginLogVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysUserLoginHistoryMapper extends BaseMapper<SysUserLoginHistory> {

    Page<SysLoginLogVO> selectLoginHistoryPage(
            Page<SysLoginLogVO> page,
            @Param("username") String username,
            @Param("loginIp") String loginIp,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    SysLoginLogVO selectLoginHistoryById(@Param("id") Long id);

    List<LogTrendPointVO> selectLoginHistoryTrend(@Param("startTime") LocalDateTime startTime);

    SysUserLoginHistory selectLatestByUser(@Param("userId") Long userId, @Param("tenantId") Long tenantId);
}
