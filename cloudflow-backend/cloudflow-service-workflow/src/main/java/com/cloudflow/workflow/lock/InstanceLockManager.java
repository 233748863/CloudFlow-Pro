package com.cloudflow.workflow.lock;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.workflow.config.WorkflowProperties;
import com.cloudflow.workflow.exception.WorkflowException;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 流程实例分布式锁管理器（提供编程式锁与提交前 Fence 校验）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InstanceLockManager {

    private static final String LOCK_PREFIX = "wf:v2:lock:inst:";

    private final RedissonClient redissonClient;
    private final WorkflowProperties properties;

    public <T> T executeWithLock(String instanceId, Supplier<T> action) {
        return executeWithLock(resolveTenantId(), instanceId, properties.lockWaitSeconds(),
                properties.lockLeaseSeconds(), action);
    }

    public <T> T executeWithLock(Long tenantId, String instanceId, int waitSeconds, int leaseSeconds, Supplier<T> action) {
        if (instanceId == null || instanceId.isBlank()) {
            throw WorkflowException.validationError("流程实例ID不能为空");
        }
        long resolvedTenant = tenantId != null ? tenantId : 100000L;
        String lockKey = LOCK_PREFIX + resolvedTenant + ":" + instanceId.trim();
        RLock lock = redissonClient.getLock(lockKey);
        int wait = waitSeconds > 0 ? waitSeconds : properties.lockWaitSeconds();
        int lease = leaseSeconds > 0 ? leaseSeconds : properties.lockLeaseSeconds();
        boolean acquired = false;
        try {
            acquired = lock.tryLock(wait, lease, TimeUnit.SECONDS);
            if (!acquired) {
                throw WorkflowException.systemBusy("当前流程正在被他人处理，请稍后重试");
            }
            registerPreCommitFence(lock, lockKey);
            return action.get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw WorkflowException.systemBusy("获取流程锁被中断，请重试");
        } finally {
            if (acquired && lock.isHeldByCurrentThread()) {
                try {
                    lock.unlock();
                } catch (IllegalMonitorStateException ex) {
                    log.warn("[WorkflowLock] 解锁时锁已失效 key={}", lockKey);
                }
            }
        }
    }

    private void registerPreCommitFence(RLock lock, String lockKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void beforeCommit(boolean readOnly) {
                if (!readOnly && !lock.isHeldByCurrentThread()) {
                    throw WorkflowException.systemBusy("流程操作锁已过期，本次提交已中止以保护数据一致性: " + lockKey);
                }
            }
        });
    }

    private Long resolveTenantId() {
        Long tenantId = TenantContext.getTenantId();
        return tenantId != null ? tenantId : UserContext.getTenantId();
    }
}
