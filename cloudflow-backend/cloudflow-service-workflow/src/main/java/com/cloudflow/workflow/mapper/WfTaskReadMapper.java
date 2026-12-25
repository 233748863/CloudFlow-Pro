package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.WfTaskRead;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfTaskReadMapper extends BaseMapper<WfTaskRead> {
    int insertIfAbsent(@Param("read") WfTaskRead read);

    int deleteByTaskId(@Param("tenantId") Long tenantId, @Param("taskId") String taskId);

    List<WfTaskRead> selectByTaskIdsAndUser(@Param("taskIds") Collection<String> taskIds,
                                            @Param("userId") Long userId);
}
