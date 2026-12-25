package com.cloudflow.workflow.service;

import com.cloudflow.workflow.domain.vo.TaskCountVO;
import com.cloudflow.workflow.domain.vo.TaskGroupsVO;
import com.cloudflow.workflow.domain.vo.TaskStatisticsVO;
import java.time.LocalDateTime;

/**
 * 任务统计服务接口（强类型 VO，零 弱类型 Map）。
 */
public interface ITaskStatisticsService {

    TaskStatisticsVO getTaskStatistics(Long userId, LocalDateTime startTime, LocalDateTime endTime);

    TaskStatisticsVO getAdminTaskStatistics(Long userId, LocalDateTime startTime, LocalDateTime endTime);

    TaskGroupsVO getTaskGroups(Long userId);

    TaskGroupsVO getAdminTaskGroups(Long userId);

    TaskCountVO getTasksCount(Long userId);
}
