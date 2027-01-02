package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.entity.WfInstance;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfInstanceMapper extends BaseMapper<WfInstance> {
    WfInstance selectByTenantAndId(@Param("tenantId") Long tenantId, @Param("instanceId") String instanceId);
    WfInstance selectByTenantAndBizKey(@Param("tenantId") Long tenantId, @Param("businessKey") String businessKey);
    WfInstance selectLatestByBiz(@Param("tenantId") Long tenantId,
                                 @Param("businessType") String businessType,
                                 @Param("businessId") Long businessId);
    List<WfInstance> selectRunningByDefVersion(@Param("tenantId") Long tenantId,
                                               @Param("definitionId") String definitionId,
                                               @Param("definitionVersionId") String definitionVersionId);
    List<WfInstance> selectByStarterAndProcessKeyAndStatuses(@Param("tenantId") Long tenantId,
                                                             @Param("startUserId") Long startUserId,
                                                             @Param("processKey") String processKey,
                                                             @Param("statuses") List<String> statuses);
    List<WfInstance> selectSubInstances(@Param("tenantId") Long tenantId,
                                        @Param("parentInstanceId") String parentInstanceId);
    long countRunningByDefinition(@Param("tenantId") Long tenantId, @Param("definitionId") String definitionId);
    long countRunningByVersion(@Param("tenantId") Long tenantId, @Param("definitionVersionId") String definitionVersionId);
    long countByStartUserAndStatuses(@Param("tenantId") Long tenantId,
                                     @Param("startUserId") Long startUserId,
                                     @Param("statuses") List<String> statuses);
    int markStarterLeft(@Param("tenantId") Long tenantId, @Param("startUserId") Long startUserId);
    IPage<WfInstance> selectFormLedgerPage(Page<WfInstance> page,
                                           @Param("tenantId") Long tenantId,
                                           @Param("formId") String formId,
                                           @Param("status") String status,
                                           @Param("keyword") String keyword,
                                           @Param("startDateFrom") String startDateFrom,
                                           @Param("startDateTo") String startDateTo);
    List<WfInstance> selectLinkableInstances(@Param("tenantId") Long tenantId,
                                             @Param("userId") Long userId,
                                             @Param("processKeys") List<String> processKeys,
                                             @Param("statuses") List<String> statuses,
                                             @Param("keyword") String keyword);
    List<WfInstance> selectFinishedInRange(@Param("tenantId") Long tenantId,
                                           @Param("fromTime") LocalDateTime fromTime,
                                           @Param("toTime") LocalDateTime toTime);
    List<Long> selectActiveTenantIdsInRange(@Param("fromTime") LocalDateTime fromTime,
                                            @Param("toTime") LocalDateTime toTime);
    List<WfInstance> selectRunningStale(@Param("beforeTime") LocalDateTime beforeTime, @Param("limit") int limit);
}
