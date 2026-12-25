package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.WfTaskAddSign;
import com.cloudflow.workflow.domain.vo.PendingSignatureVO;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfTaskAddSignMapper extends BaseMapper<WfTaskAddSign> {
    List<WfTaskAddSign> selectPendingForUpdate(@Param("tenantId") Long tenantId,
                                               @Param("instanceId") String instanceId,
                                               @Param("taskId") String taskId);

    WfTaskAddSign selectForUpdate(@Param("tenantId") Long tenantId,
                                  @Param("instanceId") String instanceId,
                                  @Param("addSignId") String addSignId);

    Page<PendingSignatureVO> selectPending(Page<PendingSignatureVO> page,
                                           @Param("tenantId") Long tenantId,
                                           @Param("userId") Long userId);

    int cancelPendingByTaskId(@Param("taskId") String taskId,
                              @Param("completeTime") LocalDateTime completeTime);

    int cancelPendingByInstance(@Param("tenantId") Long tenantId,
                                @Param("instanceId") String instanceId,
                                @Param("completeTime") LocalDateTime completeTime);
}
