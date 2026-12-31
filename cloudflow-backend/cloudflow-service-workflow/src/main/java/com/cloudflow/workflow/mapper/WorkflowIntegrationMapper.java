package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.report.PreparedReportQuery;
import com.cloudflow.common.core.report.ReportRow;
import com.cloudflow.common.core.search.BusinessSearchRow;
import com.cloudflow.workflow.domain.entity.WfTask;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 全站平台集成查询 Mapper（全局搜索、BI 报表、企微 IM 扫描与回调幂等）。
 */
@Mapper
public interface WorkflowIntegrationMapper {
    List<WfTask> selectSearchProxyTasks(@Param("tenantId") Long tenantId,
                                        @Param("userId") Long userId,
                                        @Param("pattern") String pattern);
    Page<BusinessSearchRow> selectSearchInstances(Page<BusinessSearchRow> page,
                                                  @Param("tenantId") Long tenantId,
                                                  @Param("userId") Long userId,
                                                  @Param("pattern") String pattern,
                                                  @Param("admin") boolean admin,
                                                  @Param("agentInstances") Set<String> agentInstances);
    List<WfTask> selectReportProxyTasks(@Param("tenantId") Long tenantId,
                                        @Param("userId") Long userId,
                                        @Param("query") PreparedReportQuery query,
                                        @Param("instanceMode") boolean instanceMode);
    List<ReportRow> selectReportInstances(@Param("tenantId") Long tenantId,
                                          @Param("userId") Long userId,
                                          @Param("admin") boolean admin,
                                          @Param("agentInstances") Set<String> agentInstances,
                                          @Param("query") PreparedReportQuery query);
    List<ReportRow> selectReportTasks(@Param("tenantId") Long tenantId,
                                      @Param("userId") Long userId,
                                      @Param("admin") boolean admin,
                                      @Param("agentTasks") Set<String> agentTasks,
                                      @Param("allowTodo") boolean allowTodo,
                                      @Param("allowHandled") boolean allowHandled,
                                      @Param("query") PreparedReportQuery query);
    List<WfTask> selectPendingImScanTasks(@Param("afterTaskId") String afterTaskId);
    String selectImCallbackActionId(@Param("tenantId") Long tenantId,
                                    @Param("sourceDedupKey") String sourceDedupKey,
                                    @Param("taskId") String taskId,
                                    @Param("operatorId") Long operatorId,
                                    @Param("actionType") String actionType);
}
