package com.cloudflow.workflow.config;

import com.cloudflow.common.config.ContextTaskDecorator;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 工作流异步执行线程池配置，自动透传租户与用户上下文。
 */
@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig implements AsyncConfigurer {

    @Bean("workflowExecutor")
    public ThreadPoolTaskExecutor workflowExecutor() {
        return buildExecutor("wf-async-", 8, 20, 200);
    }

    @Bean("notificationExecutor")
    public ThreadPoolTaskExecutor notificationExecutor() {
        return buildExecutor("wf-notify-", 4, 12, 200);
    }

    @Bean("httpTriggerExecutor")
    public ThreadPoolTaskExecutor httpTriggerExecutor() {
        return buildExecutor("wf-http-trigger-", 4, 16, 100);
    }

    private ThreadPoolTaskExecutor buildExecutor(String prefix, int core, int max, int queue) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(core);
        executor.setMaxPoolSize(max);
        executor.setQueueCapacity(queue);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix(prefix);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.setTaskDecorator(new ContextTaskDecorator());
        executor.initialize();
        return executor;
    }

    @Override
    public Executor getAsyncExecutor() {
        return workflowExecutor();
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) -> log.error("[WorkflowAsync] 异步执行异常 method={}", method.getName(), ex);
    }
}
