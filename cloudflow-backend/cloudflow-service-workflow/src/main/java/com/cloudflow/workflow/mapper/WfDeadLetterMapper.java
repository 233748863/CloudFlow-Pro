package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos;
import com.cloudflow.workflow.domain.entity.WfDeadLetter;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfDeadLetterMapper extends BaseMapper<WfDeadLetter> {
    WfDeadLetter selectByCompositeKey(@Param("tenantId") Long tenantId,
                                      @Param("sourceType") String sourceType,
                                      @Param("instanceId") String instanceId,
                                      @Param("dedupKey") String dedupKey);
    IPage<WfDeadLetter> selectDlqPage(Page<WfDeadLetter> page,
                                      @Param("tenantId") Long tenantId,
                                      @Param("q") MonitorDtos.DlqQuery query);
    long countPending(@Param("tenantId") Long tenantId);
    long countSince(@Param("tenantId") Long tenantId, @Param("since") LocalDateTime since);
}
