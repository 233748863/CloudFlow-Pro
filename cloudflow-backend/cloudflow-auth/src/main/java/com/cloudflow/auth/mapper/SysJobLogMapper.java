package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysJobLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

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
}
