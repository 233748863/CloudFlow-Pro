package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.dto.approval.WfApprovalListQueryDTO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalWorkspaceViewVO;
import com.cloudflow.workflow.domain.vo.approval.WfApprovalListItemVO;
import com.cloudflow.workflow.domain.vo.approval.WfApprovalTabCountsVO;
import com.cloudflow.workflow.domain.vo.approval.WfWorkplacePendingVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 流程审批中心与沉浸式审批抽屉 100% XML 聚合 Mapper
 */
@Mapper
public interface ApprovalCenterMapper {

    WfApprovalTabCountsVO selectTabCounts(@Param("tenantId") Long tenantId,
                                          @Param("userId") Long userId);

    Page<WfApprovalListItemVO> selectTodoPage(Page<WfApprovalListItemVO> page,
                                              @Param("tenantId") Long tenantId,
                                              @Param("userId") Long userId,
                                              @Param("query") WfApprovalListQueryDTO query);

    Page<WfApprovalListItemVO> selectDonePage(Page<WfApprovalListItemVO> page,
                                              @Param("tenantId") Long tenantId,
                                              @Param("userId") Long userId,
                                              @Param("query") WfApprovalListQueryDTO query);

    Page<WfApprovalListItemVO> selectInitiatedPage(Page<WfApprovalListItemVO> page,
                                                   @Param("tenantId") Long tenantId,
                                                   @Param("userId") Long userId,
                                                   @Param("query") WfApprovalListQueryDTO query);

    Page<WfApprovalListItemVO> selectCcPage(Page<WfApprovalListItemVO> page,
                                            @Param("tenantId") Long tenantId,
                                            @Param("userId") Long userId,
                                            @Param("query") WfApprovalListQueryDTO query);

    Page<WfApprovalListItemVO> selectDraftsPage(Page<WfApprovalListItemVO> page,
                                                @Param("tenantId") Long tenantId,
                                                @Param("userId") Long userId,
                                                @Param("query") WfApprovalListQueryDTO query);

    List<WfWorkplacePendingVO.PendingTaskBrief> selectPendingBriefs(@Param("tenantId") Long tenantId,
                                                                    @Param("userId") Long userId,
                                                                    @Param("limit") int limit);

    ApprovalWorkspaceViewVO.InstanceSummary selectInstanceSummary(@Param("tenantId") Long tenantId,
                                                                  @Param("instanceId") String instanceId);

    ApprovalWorkspaceViewVO.CurrentTask selectTaskDetailById(@Param("tenantId") Long tenantId,
                                                             @Param("taskId") String taskId);

    ApprovalWorkspaceViewVO.CurrentTask selectActiveTaskForUser(@Param("tenantId") Long tenantId,
                                                                @Param("instanceId") String instanceId,
                                                                @Param("userId") Long userId);

    List<ApprovalWorkspaceViewVO.TraceItem> selectTaskHistories(@Param("tenantId") Long tenantId,
                                                                @Param("instanceId") String instanceId);

    List<ApprovalWorkspaceViewVO.ActiveNode> selectActiveNodes(@Param("tenantId") Long tenantId,
                                                               @Param("instanceId") String instanceId);

    List<ApprovalWorkspaceViewVO.AttachmentItem> selectAttachments(@Param("tenantId") Long tenantId,
                                                                   @Param("instanceId") String instanceId);
}
