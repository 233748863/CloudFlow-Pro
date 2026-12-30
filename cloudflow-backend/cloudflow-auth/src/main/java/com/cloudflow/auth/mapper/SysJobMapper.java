package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysJob;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysJobMapper extends BaseMapper<SysJob> {

    SysJob selectIncludingDeleted(@Param("jobId") Long jobId);

    Long lockActiveImportTenant(@Param("tenantId") Long tenantId);

    List<SysJob> selectBusinessJobs(@Param("tenantId") Long tenantId,
                                    @Param("handlerName") String handlerName,
                                    @Param("serviceNames") List<String> serviceNames);

    List<SysJob> selectBusinessJobsForUpdate(@Param("tenantId") Long tenantId,
                                             @Param("handlerName") String handlerName,
                                             @Param("serviceNames") List<String> serviceNames);

    Page<SysJob> selectJobPage(Page<SysJob> page,
                               @Param("tenantId") Long tenantId,
                               @Param("jobName") String jobName,
                               @Param("jobGroup") String jobGroup,
                               @Param("serviceName") String serviceName,
                               @Param("status") String status,
                               @Param("triggerType") String triggerType);

    SysJob selectOwnedJob(@Param("jobId") Long jobId, @Param("tenantId") Long tenantId);

    int softDeleteJob(@Param("jobId") Long jobId,
                      @Param("tenantId") Long tenantId,
                      @Param("version") Integer version,
                      @Param("updateBy") String updateBy,
                      @Param("updateTime") LocalDateTime updateTime);

    int clearNextFireTime(@Param("jobId") Long jobId);

    int updateLastFireTime(@Param("jobId") Long jobId, @Param("lastFireTime") LocalDateTime lastFireTime);

    int updateFireTimes(@Param("jobId") Long jobId,
                        @Param("lastFireTime") LocalDateTime lastFireTime,
                        @Param("nextFireTime") LocalDateTime nextFireTime);

    List<SysJob> selectEnabledJobs();

    int updateConsecutiveFailCount(@Param("jobId") Long jobId, @Param("failCount") int failCount);
}
