package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos;
import com.cloudflow.workflow.domain.entity.WfAlert;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfAlertMapper extends BaseMapper<WfAlert> {
    WfAlert selectByDedupKey(@Param("tenantId") Long tenantId, @Param("dedupKey") String dedupKey);
    IPage<WfAlert> selectAlertPage(Page<WfAlert> page,
                                   @Param("tenantId") Long tenantId,
                                   @Param("q") MonitorDtos.AlertQuery query);
    long countUnresolved(@Param("tenantId") Long tenantId);
    long countSince(@Param("tenantId") Long tenantId, @Param("since") LocalDateTime since);
    int resolveByInstance(@Param("tenantId") Long tenantId,
                          @Param("instanceId") String instanceId,
                          @Param("resolveAction") String resolveAction,
                          @Param("resolveNote") String resolveNote,
                          @Param("resolvedAt") LocalDateTime resolvedAt);
}
