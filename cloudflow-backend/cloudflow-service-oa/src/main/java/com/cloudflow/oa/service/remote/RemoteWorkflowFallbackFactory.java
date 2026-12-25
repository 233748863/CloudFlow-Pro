package com.cloudflow.oa.service.remote;

import com.cloudflow.common.core.domain.ProcessStartResult;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.event.workflow.WorkflowFallbackRetryPublisher;
import com.cloudflow.oa.domain.dto.InternalWorkflowStartDTO;
import com.cloudflow.oa.domain.dto.BusinessProcessInvalidateDTO;
import com.cloudflow.oa.domain.dto.WorkflowProcessStartDTO;
import com.cloudflow.oa.domain.dto.WorkflowRecallDTO;
import com.cloudflow.oa.domain.dto.WorkflowTaskCompleteDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 远程工作流服务降级处理
 * 当工作流服务不可用时，提供降级响应
 * 
 * @author CloudFlow
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RemoteWorkflowFallbackFactory implements FallbackFactory<RemoteWorkflowService> {

    private final WorkflowFallbackRetryPublisher retryPublisher;
    
    @Override
    public RemoteWorkflowService create(Throwable cause) {
        log.error("工作流服务调用失败: {}", cause.getMessage());
        
        return new RemoteWorkflowService() {
            @Override
            public R<ProcessStartResult> startProcess(WorkflowProcessStartDTO req) {
                log.error("启动工作流失败，请求参数: {}", req);
                retryPublisher.publish("cloudflow-oa", "startProcess", req, cause);
                return R.fail("workflow service unavailable, retry submitted to outbox");
            }

            @Override
            public R<ProcessStartResult> startProcessInternal(InternalWorkflowStartDTO req) {
                log.error("内部启动工作流失败，请求参数: {}", req);
                retryPublisher.publish("cloudflow-oa", "startProcessInternal", req, cause);
                return R.fail("workflow service unavailable, retry submitted to outbox");
            }

            @Override
            public R<?> invalidateByBusiness(BusinessProcessInvalidateDTO req) {
                log.error("按业务作废工作流失败，请求参数: {}", req);
                return R.fail("工作流服务暂时不可用，请稍后重试");
            }
            
            @Override
            public R<?> completeTask(WorkflowTaskCompleteDTO req) {
                log.error("完成任务失败，请求参数: {}", req);
                return R.fail("工作流服务暂时不可用，请稍后重试");
            }

            @Override
            public R<?> recallProcess(WorkflowRecallDTO req) {
                log.error("撤回流程失败，请求参数: {}", req);
                return R.fail("工作流服务暂时不可用，请稍后重试");
            }
            
            @Override
            public R<?> getProcessInstance(String processInstanceId) {
                log.error("查询流程实例失败，流程实例ID: {}", processInstanceId);
                return R.fail("工作流服务暂时不可用");
            }
            
            @Override
            public R<Map<String, Integer>> getTasksCount() {
                log.warn("获取待办任务数量失败，返回默认值0");
                // 降级时返回空统计，不影响工作台展示
                Map<String, Integer> defaultCount = new HashMap<>();
                defaultCount.put("todo", 0);
                defaultCount.put("doing", 0);
                return R.ok(defaultCount);
            }
            
            @Override
            public R<Map<String, Object>> getTaskStatistics(Long userId, String startDate, String endDate) {
                log.warn("获取任务统计失败，用户ID: {}", userId);
                return R.ok(new HashMap<>());
            }
            
            @Override
            public R<Map<String, Object>> getTaskGroups(Long userId) {
                log.warn("获取任务分组失败，用户ID: {}", userId);
                return R.ok(new HashMap<>());
            }

            @Override
            public R<com.cloudflow.oa.domain.vo.workplace.RemoteWorkflowPendingVO> getWorkplacePending(
                    String innerCall, String fromService, Long userId, int limit) {
                log.warn("获取工作台待办摘要失败，降级标记 workflow 模块不可用: userId={}", userId);
                return R.fail("工作流待办服务暂不可用");
            }
        };
    }

}
