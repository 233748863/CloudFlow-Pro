package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysJobHandler;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysJobHandlerMapper extends BaseMapper<SysJobHandler> {
    int upsert(@Param("serviceName") String serviceName,
               @Param("handlerName") String handlerName,
               @Param("handlerDesc") String handlerDesc,
               @Param("reportTime") LocalDateTime reportTime);

    List<SysJobHandler> selectHandlersByService(@Param("serviceName") String serviceName);

    int markStaleHandlersOffline(@Param("cutoffTime") LocalDateTime cutoffTime,
                                 @Param("updateTime") LocalDateTime updateTime);

    SysJobHandler selectOnlineHandler(@Param("serviceName") String serviceName,
                                      @Param("handlerName") String handlerName);
}
