package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysJobLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysJobLogMapper extends BaseMapper<SysJobLog> {
    Page<SysJobLog> selectLogPage(Page<SysJobLog> page,
                                  @Param("tenantId") Long tenantId,
                                  @Param("jobId") Long jobId,
                                  @Param("handlerName") String handlerName,
                                  @Param("executeStatus") String executeStatus,
                                  @Param("beginTime") LocalDateTime beginTime,
                                  @Param("endTime") LocalDateTime endTime);

    int deleteBefore(@Param("tenantId") Long tenantId, @Param("before") LocalDateTime before);

    SysJobLog lockRunningOrganizationSync(@Param("tenantId") Long tenantId, @Param("executeNo") String executeNo);

    SysJobLog selectByLogIdAndTenant(@Param("logId") Long logId, @Param("tenantId") Long tenantId);

    SysJobLog selectByExecuteNo(@Param("executeNo") String executeNo);

    SysJobLog selectByTenantAndExecuteNo(@Param("tenantId") Long tenantId, @Param("executeNo") String executeNo);

    long countRunningByJobId(@Param("jobId") Long jobId);

    int markDispatchFailed(@Param("executeNo") String executeNo,
                           @Param("detail") String detail,
                           @Param("dispatchRetryIndex") Integer dispatchRetryIndex,
                           @Param("endTime") LocalDateTime endTime);

    int markSkippedIfRunning(@Param("executeNo") String executeNo,
                             @Param("reason") String reason,
                             @Param("dispatchRetryIndex") Integer dispatchRetryIndex,
                             @Param("endTime") LocalDateTime endTime);

    int updateDispatchRetryIndex(@Param("logId") Long logId, @Param("dispatchRetryIndex") int dispatchRetryIndex);

    List<SysJobLog> selectRunningBefore(@Param("beforeTime") LocalDateTime beforeTime);

    int completeIfRunning(@Param("executeNo") String executeNo,
                          @Param("managedSync") boolean managedSync,
                          @Param("expectedResultMsg") String expectedResultMsg,
                          @Param("status") String status,
                          @Param("affectedRows") Integer affectedRows,
                          @Param("resultMsg") String resultMsg,
                          @Param("exceptionStack") String exceptionStack,
                          @Param("executorIp") String executorIp,
                          @Param("durationMs") Long durationMs,
                          @Param("completedAt") LocalDateTime completedAt);

    int deleteSuccessByExecuteNo(@Param("executeNo") String executeNo);
}
