package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.WfNodeRecord;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 节点执行记录 Mapper（100% SQL 位于 WfNodeRecordMapper.xml）。
 */
@Mapper
public interface WfNodeRecordMapper extends BaseMapper<WfNodeRecord> {

    int cancelRunningByNodes(@Param("instanceId") String instanceId,
                             @Param("nodeKeys") Collection<String> nodeKeys,
                             @Param("endTime") LocalDateTime endTime);

    WfNodeRecord selectLatestRunningByInstanceAndNode(@Param("instanceId") String instanceId,
                                                      @Param("nodeKey") String nodeKey);

    long countRunningByInstanceAndNode(@Param("instanceId") String instanceId,
                                       @Param("nodeKey") String nodeKey);

    int closeRunningByInstance(@Param("instanceId") String instanceId,
                               @Param("endTime") LocalDateTime endTime);

    List<WfNodeRecord> selectByInstanceOrdered(@Param("instanceId") String instanceId);
}
