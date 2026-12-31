package com.cloudflow.workflow.config;

import com.cloudflow.common.redis.config.RuntimeSysConfigService;
import com.cloudflow.common.redis.config.SysConfigKeys;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

/**
 * 工作流 v2 核心运行配置，优先读取 sys_config 运行时配置，未配置时回落本地默认值。
 */
@Data
@Component
@RefreshScope
@ConfigurationProperties(prefix = "cloudflow.workflow")
public class WorkflowProperties {

    @Autowired(required = false)
    private RuntimeSysConfigService runtimeSysConfigService;

    private Engine engine = new Engine();
    private Lock lock = new Lock();
    private Script script = new Script();
    private Recall recall = new Recall();
    private Draft draft = new Draft();

    public int maxExecutionDepth() {
        return getInt("sys.workflow.maxDepth", engine.getMaxDepth());
    }

    public int maxRetryCount() {
        return getInt("sys.workflow.maxRetryCount", engine.getMaxRetryCount());
    }

    public int lockWaitSeconds() {
        return getInt("sys.workflow.lock.waitSeconds", lock.getWaitSeconds());
    }

    public int lockLeaseSeconds() {
        return getInt("sys.workflow.lock.leaseSeconds", lock.getLeaseSeconds());
    }

    public int recallTimeoutHours() {
        return getInt("sys.workflow.recallTimeoutHours", recall.getTimeoutHours());
    }

    public boolean scriptEnabled() {
        if (runtimeSysConfigService == null) {
            return script.isEnabled();
        }
        return runtimeSysConfigService.getBoolean(SysConfigKeys.WORKFLOW_SCRIPT_ENABLED, script.isEnabled());
    }

    public long scriptTimeoutMs() {
        if (runtimeSysConfigService == null) {
            return script.getTimeoutMs();
        }
        return runtimeSysConfigService.getLong(SysConfigKeys.WORKFLOW_SCRIPT_TIMEOUT_MS, script.getTimeoutMs());
    }

    public int draftExpireDays() {
        return getInt("sys.workflow.draft.expireDays", draft.getExpireDays());
    }

    private int getInt(String key, int defaultValue) {
        return runtimeSysConfigService == null ? defaultValue : runtimeSysConfigService.getInt(key, defaultValue);
    }

    @Data
    public static class Engine {
        private int maxDepth = 500;
        private int maxRetryCount = 5;
        private int httpTimeoutMs = 5000;
    }

    @Data
    public static class Lock {
        private int waitSeconds = 10;
        private int leaseSeconds = 30;
    }

    @Data
    public static class Script {
        private boolean enabled = true;
        private long timeoutMs = 2000L;
    }

    @Data
    public static class Recall {
        private int timeoutHours = 24;
    }

    @Data
    public static class Draft {
        private int expireDays = 30;
    }
}
