package com.cloudflow.common.log.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.log.domain.SysApiErrorLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface SysApiErrorLogMapper extends BaseMapper<SysApiErrorLog> {

    Page<SysApiErrorLog> selectErrorPage(
            Page<SysApiErrorLog> page,
            @Param("tenantId") Long tenantId,
            @Param("serviceName") String serviceName,
            @Param("exceptionClass") String exceptionClass,
            @Param("status") String status,
            @Param("traceId") String traceId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    SysApiErrorLog selectOwnedErrorById(@Param("tenantId") Long tenantId, @Param("errorId") Long errorId);

    Page<SysApiErrorLog> selectByTraceIdPage(
            Page<SysApiErrorLog> page,
            @Param("tenantId") Long tenantId,
            @Param("traceId") String traceId);
}
