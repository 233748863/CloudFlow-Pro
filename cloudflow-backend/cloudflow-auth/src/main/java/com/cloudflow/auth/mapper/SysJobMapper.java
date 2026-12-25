package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysJob;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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
}
