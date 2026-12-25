package com.cloudflow.workflow.service;

import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.domain.vo.TaskActionResultVO;
import com.cloudflow.workflow.domain.vo.WfTaskVO;
import java.util.List;
import java.util.Map;

/**
 * 任务操作服务接口（强类型 VO，零实体暴露）。
 */
public interface IWfTaskService {

    R<TaskActionResultVO> completeTask(String taskId, String action, String comment,
                                       Map<String, Object> variables, String delegateUserId);

    R<TaskActionResultVO> completeAutomaticTask(String taskId, String action, String comment,
                                                Map<String, Object> variables);

    R<TaskActionResultVO> rejectTask(String taskId, String targetNodeKey, String comment);

    R<TaskActionResultVO> rejectTask(String taskId, String targetNodeKey, String comment, String strategy);

    /** 委派/征询：创建 taskKind=CONSULT 子任务，目标人回复后自动归还原任务 */
    R<TaskActionResultVO> consultTask(String taskId, Long targetUserId, String comment);

    PageResult<WfTaskVO> getTodoTasks(Long userId, PageQuery pageQuery);

    WfTaskVO getTodoTask(String taskId);

    PageResult<WfTaskVO> getDoneTasks(Long userId, PageQuery pageQuery);

    void readTask(String taskId, Long userId);

    R<TaskActionResultVO> urgeTask(String taskId, String reason);

    R<TaskActionResultVO> addSignature(String taskId, List<Long> userIds, String comment);

    R<TaskActionResultVO> reductionSignature(String taskId, List<Long> userIds, String comment);

    R<TaskActionResultVO> removeOrderedSignatures(String taskId, List<Long> userIds, String reason);
}
