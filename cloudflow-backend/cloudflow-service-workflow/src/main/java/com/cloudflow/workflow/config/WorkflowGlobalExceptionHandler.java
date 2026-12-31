package com.cloudflow.workflow.config;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.exception.WorkflowException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 工作流模块异常统一拦截器。
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.cloudflow.workflow")
public class WorkflowGlobalExceptionHandler {

    @ExceptionHandler(WorkflowException.class)
    public R<Void> handleWorkflowException(WorkflowException ex) {
        if (ex.getHttpStatus() >= 500) {
            log.error("[WorkflowException] code={} msg={}", ex.getCode(), ex.getMessage(), ex);
        } else {
            log.warn("[WorkflowException] code={} msg={}", ex.getCode(), ex.getMessage());
        }
        return R.fail(ex.getHttpStatus(), ex.getMessage());
    }
}
