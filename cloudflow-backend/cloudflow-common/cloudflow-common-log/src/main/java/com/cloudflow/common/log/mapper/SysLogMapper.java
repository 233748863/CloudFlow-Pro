package com.cloudflow.common.log.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.log.domain.LogTrendAggregate;
import com.cloudflow.common.log.domain.SysLogEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 操作日志 Mapper
 */
@Mapper
public interface SysLogMapper extends BaseMapper<SysLogEntity> {

    Page<SysLogEntity> selectOperationLogPage(
            Page<SysLogEntity> page,
            @Param("title") String title,
            @Param("createBy") String createBy,
            @Param("logType") String logType,
            @Param("requestUri") String requestUri,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    List<LogTrendAggregate> selectOperationLogTrend(@Param("startTime") LocalDateTime startTime);

    Page<SysLogEntity> selectByTraceIdPage(
            Page<SysLogEntity> page,
            @Param("tenantId") Long tenantId,
            @Param("traceId") String traceId);
}
