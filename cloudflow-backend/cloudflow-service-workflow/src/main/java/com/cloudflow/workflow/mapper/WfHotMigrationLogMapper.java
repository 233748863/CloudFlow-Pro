package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfHotMigrationLog;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfHotMigrationLogMapper extends BaseMapper<WfHotMigrationLog> {
    List<WfHotMigrationLog> selectByDefinitionId(@Param("tenantId") Long tenantId,
                                                 @Param("definitionId") String definitionId);
}
