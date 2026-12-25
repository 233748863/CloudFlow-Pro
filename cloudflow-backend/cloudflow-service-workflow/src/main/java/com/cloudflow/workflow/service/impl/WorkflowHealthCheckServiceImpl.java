package com.cloudflow.workflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cloudflow.common.redis.core.RedisCache;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.WfTask;
import com.cloudflow.workflow.domain.vo.WorkflowHealthVO;
import com.cloudflow.workflow.mapper.WfProcessInstanceMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.IWorkflowHealthCheckService;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 流程引擎健康检查服务实现（强类型 VO 输出）。
 */
@Service
public class WorkflowHealthCheckServiceImpl implements IWorkflowHealthCheckService {

    private static final Logger log = LoggerFactory.getLogger(WorkflowHealthCheckServiceImpl.class);

    @Autowired
    private WfProcessInstanceMapper processInstanceMapper;

    @Autowired
    private WfTaskMapper taskMapper;

    @Autowired
    private RedisCache redisCache;

    @Autowired
    private RedissonClient redissonClient;

    @Override
    public WorkflowHealthVO performHealthCheck() {
        String overallStatus = "UP";
        WorkflowHealthVO.ComponentHealthVO databaseHealth;
        WorkflowHealthVO.ComponentHealthVO redisHealth;
        WorkflowHealthVO.ComponentHealthVO lockHealth;
        WorkflowHealthVO.EngineHealthVO engineHealth;
        long zombieCount = 0L;

        try {
            Long instanceCount = processInstanceMapper.selectCount(null);
            databaseHealth = WorkflowHealthVO.ComponentHealthVO.builder()
                    .status("UP")
                    .instanceCount(instanceCount)
                    .build();
        } catch (Exception e) {
            databaseHealth = WorkflowHealthVO.ComponentHealthVO.builder()
                    .status("DOWN")
                    .error(e.getMessage())
                    .build();
            overallStatus = "DOWN";
        }

        try {
            redisCache.setCacheObject("sys:wf:health:ping", "pong");
            String pong = redisCache.getCacheObject("sys:wf:health:ping");
            redisHealth = WorkflowHealthVO.ComponentHealthVO.builder()
                    .status("pong".equals(pong) ? "UP" : "DOWN")
                    .build();
        } catch (Exception e) {
            redisHealth = WorkflowHealthVO.ComponentHealthVO.builder()
                    .status("DOWN")
                    .error(e.getMessage())
                    .build();
            overallStatus = "DOWN";
        }

        try {
            boolean lockAvailable = redissonClient.getLock("sys:wf:health:lock").tryLock();
            if (lockAvailable) {
                redissonClient.getLock("sys:wf:health:lock").unlock();
            }
            lockHealth = WorkflowHealthVO.ComponentHealthVO.builder().status("UP").build();
        } catch (Exception e) {
            lockHealth = WorkflowHealthVO.ComponentHealthVO.builder()
                    .status("DOWN")
                    .error(e.getMessage())
                    .build();
            if ("UP".equals(overallStatus)) {
                overallStatus = "DEGRADED";
            }
        }

        try {
            Long runningCount = processInstanceMapper.selectCount(
                    new LambdaQueryWrapper<WfProcessInstance>().eq(WfProcessInstance::getStatus, "RUNNING")
            );
            Long pendingTaskCount = taskMapper.selectCount(
                    new LambdaQueryWrapper<WfTask>().eq(WfTask::getStatus, "TODO")
            );
            engineHealth = WorkflowHealthVO.EngineHealthVO.builder()
                    .status("UP")
                    .runningInstances(runningCount)
                    .pendingTasks(pendingTaskCount)
                    .build();
        } catch (Exception e) {
            engineHealth = WorkflowHealthVO.EngineHealthVO.builder()
                    .status("DOWN")
                    .error(e.getMessage())
                    .build();
        }

        try {
            List<String> runningInstanceIds = processInstanceMapper.selectList(
                    new LambdaQueryWrapper<WfProcessInstance>()
                            .select(WfProcessInstance::getInstanceId)
                            .eq(WfProcessInstance::getStatus, "RUNNING")
            ).stream()
                    .map(WfProcessInstance::getInstanceId)
                    .collect(Collectors.toList());

            if (!runningInstanceIds.isEmpty()) {
                Set<String> activeInstanceIds = new HashSet<>(taskMapper.selectList(
                        new LambdaQueryWrapper<WfTask>()
                                .select(WfTask::getInstanceId)
                                .in(WfTask::getInstanceId, runningInstanceIds)
                                .eq(WfTask::getStatus, "TODO")
                ).stream()
                        .map(WfTask::getInstanceId)
                        .distinct()
                        .collect(Collectors.toList()));
                zombieCount = runningInstanceIds.stream()
                        .filter(instanceId -> !activeInstanceIds.contains(instanceId))
                        .count();
            }
        } catch (Exception e) {
            log.warn("[performHealthCheck] 僵尸实例检测失败: {}", e.getMessage());
        }

        log.info("[performHealthCheck] 健康检查完成, status={}", overallStatus);
        return WorkflowHealthVO.builder()
                .status(overallStatus)
                .timestamp(System.currentTimeMillis())
                .database(databaseHealth)
                .redis(redisHealth)
                .distributedLock(lockHealth)
                .engine(engineHealth)
                .zombieInstances(zombieCount)
                .build();
    }
}
