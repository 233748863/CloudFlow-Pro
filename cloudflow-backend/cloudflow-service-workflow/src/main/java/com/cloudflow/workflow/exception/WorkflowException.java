package com.cloudflow.workflow.exception;

import lombok.Getter;

/**
 * 工作流领域统一业务异常。
 */
@Getter
public class WorkflowException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String code;
    private final int httpStatus;

    public WorkflowException(String code, String message) {
        this(code, message, 400);
    }

    public WorkflowException(String code, String message, int httpStatus) {
        super(message);
        this.code = code;
        this.httpStatus = httpStatus;
    }

    public WorkflowException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.httpStatus = 500;
    }

    public static WorkflowException validationError(String message) {
        return new WorkflowException("VALIDATION_ERROR", message, 400);
    }

    public static WorkflowException permissionDenied(String message) {
        return new WorkflowException("PERMISSION_DENIED", message, 403);
    }

    public static WorkflowException notFound(String message) {
        return new WorkflowException("NOT_FOUND", message, 404);
    }

    public static WorkflowException invalidState(String message) {
        return new WorkflowException("INVALID_STATE", message, 409);
    }

    public static WorkflowException conflict(String message) {
        return new WorkflowException("CONFLICT", message, 409);
    }

    public static WorkflowException systemBusy(String message) {
        return new WorkflowException("SYSTEM_BUSY", message, 429);
    }

    public static WorkflowException duplicateGuard(String message) {
        return new WorkflowException("DUPLICATE_GUARD", message, 409);
    }

    public static WorkflowException exclusiveLinkConflict(String message) {
        return new WorkflowException("EXCLUSIVE_LINK_CONFLICT", message, 409);
    }

    public static WorkflowException verifyFailed(String message) {
        return new WorkflowException("VERIFY_FAILED", message, 403);
    }

    public static WorkflowException scriptRejected(String message) {
        return new WorkflowException("SCRIPT_REJECTED", message, 400);
    }

    public static WorkflowException imDetailsRequired(String message) {
        return new WorkflowException("IM_TASK_DETAILS_REQUIRED", message, 400);
    }

    public static WorkflowException agentForbidden(String message) {
        return new WorkflowException("AGENT_FORBIDDEN", message, 403);
    }
}
