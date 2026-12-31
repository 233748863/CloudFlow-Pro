package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos;
import com.cloudflow.workflow.domain.vo.inner.InnerContractModels;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ApprovalQueryMapper {
    ApprovalVos.TabCountsVO selectTabCounts(@Param("tenantId") Long tenantId, @Param("userId") Long userId);
    IPage<ApprovalVos.ApprovalTaskItemVO> selectTodoPage(Page<ApprovalVos.ApprovalTaskItemVO> page,
                                                         @Param("tenantId") Long tenantId,
                                                         @Param("userId") Long userId,
                                                         @Param("q") ApprovalDtos.TaskListQuery query);
    IPage<ApprovalVos.ApprovalTaskItemVO> selectDonePage(Page<ApprovalVos.ApprovalTaskItemVO> page,
                                                         @Param("tenantId") Long tenantId,
                                                         @Param("userId") Long userId,
                                                         @Param("q") ApprovalDtos.TaskListQuery query);
    IPage<ApprovalVos.ApprovalTaskItemVO> selectInitiatedPage(Page<ApprovalVos.ApprovalTaskItemVO> page,
                                                              @Param("tenantId") Long tenantId,
                                                              @Param("userId") Long userId,
                                                              @Param("q") ApprovalDtos.TaskListQuery query);
    IPage<ApprovalVos.ApprovalTaskItemVO> selectCcPage(Page<ApprovalVos.ApprovalTaskItemVO> page,
                                                       @Param("tenantId") Long tenantId,
                                                       @Param("userId") Long userId,
                                                       @Param("q") ApprovalDtos.TaskListQuery query);
    IPage<ApprovalVos.ApprovalTaskItemVO> selectDraftPage(Page<ApprovalVos.ApprovalTaskItemVO> page,
                                                          @Param("tenantId") Long tenantId,
                                                          @Param("userId") Long userId,
                                                          @Param("q") ApprovalDtos.TaskListQuery query);
    List<InnerContractModels.PendingTaskBrief> selectWorkplacePendingItems(@Param("tenantId") Long tenantId,
                                                                           @Param("userId") Long userId,
                                                                           @Param("limit") int limit);
}
