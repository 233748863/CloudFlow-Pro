package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfMetricHourly;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfMetricHourlyMapper extends BaseMapper<WfMetricHourly> {
    int upsertHourly(@Param("m") WfMetricHourly metric);
    List<WfMetricHourly> selectRange(@Param("tenantId") Long tenantId,
                                     @Param("processKey") String processKey,
                                     @Param("fromTime") LocalDateTime fromTime,
                                     @Param("toTime") LocalDateTime toTime);
    List<WfMetricHourly> selectProcessAvgDuration(@Param("tenantId") Long tenantId,
                                                  @Param("fromTime") LocalDateTime fromTime);
}
