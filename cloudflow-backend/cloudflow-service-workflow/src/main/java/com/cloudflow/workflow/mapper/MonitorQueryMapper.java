package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MonitorQueryMapper {
    long countRunningInstances(@Param("tenantId") Long tenantId);
    long countCompletedBetween(@Param("tenantId") Long tenantId,
                               @Param("fromTime") LocalDateTime fromTime,
                               @Param("toTime") LocalDateTime toTime);
    long countTimeoutTodoTasks(@Param("tenantId") Long tenantId);
    IPage<MonitorVos.MonitorInstanceVO> selectMonitorInstancePage(Page<MonitorVos.MonitorInstanceVO> page,
                                                                  @Param("tenantId") Long tenantId,
                                                                  @Param("q") MonitorDtos.InstanceQuery query);
    List<MonitorVos.BottleneckItemVO> selectNodeBottlenecks(@Param("tenantId") Long tenantId,
                                                            @Param("fromTime") LocalDateTime fromTime,
                                                            @Param("limit") int limit);
    List<MonitorVos.FunnelStageVO> selectProcessFunnel(@Param("tenantId") Long tenantId,
                                                       @Param("processKey") String processKey,
                                                       @Param("fromTime") LocalDateTime fromTime);
    List<MonitorVos.EfficiencyRankVO> selectProcessEfficiencyRanks(@Param("tenantId") Long tenantId,
                                                                   @Param("fromTime") LocalDateTime fromTime,
                                                                   @Param("limit") int limit);
    List<MonitorVos.EfficiencyRankVO> selectApproverEfficiencyRanks(@Param("tenantId") Long tenantId,
                                                                    @Param("fromTime") LocalDateTime fromTime,
                                                                    @Param("limit") int limit);
}
