package com.cloudflow.common.workflow.callback.service;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.tenant.TenantBroker;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.common.workflow.callback.handler.ApprovalResultHandler;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 基于 {@link ApprovalResultHandler} 的默认回调分发实现（v2.1 全终态 + 业务类型大小写/前缀归一化路由）。
 */
@Slf4j
public class DefaultWorkflowCallbackDispatcher implements WorkflowCallbackService {

    private final List<ApprovalResultHandler> handlers;
    private final Map<String, ApprovalResultHandler> handlerMap = new HashMap<>();
    private final Map<String, ApprovalResultHandler> normalizedHandlerMap = new HashMap<>();

    public DefaultWorkflowCallbackDispatcher(List<ApprovalResultHandler> handlers) {
        this.handlers = handlers;
    }

    @PostConstruct
    public void init() {
        for (ApprovalResultHandler handler : handlers) {
            String key = handler.getSupportedBusinessType();
            if (key == null || key.isBlank()) {
                continue;
            }
            handlerMap.put(key, handler);
            String upper = key.trim().toUpperCase(Locale.ROOT);
            normalizedHandlerMap.put(upper, handler);
            if (upper.startsWith("OA_")) {
                normalizedHandlerMap.putIfAbsent(upper.substring(3), handler);
            } else {
                normalizedHandlerMap.putIfAbsent("OA_" + upper, handler);
            }
            if ("BIZ_CONTRACT".equals(upper)) {
                normalizedHandlerMap.putIfAbsent("OA_CONTRACT", handler);
            } else if ("PROJECT_APPROVAL".equals(upper)) {
                normalizedHandlerMap.putIfAbsent("OA_PROJECT", handler);
            } else if ("VEHICLE_APPROVAL".equals(upper)) {
                normalizedHandlerMap.putIfAbsent("OA_VEHICLE_USAGE", handler);
            } else if ("VISITOR_APPROVAL".equals(upper)) {
                normalizedHandlerMap.putIfAbsent("OA_VISITOR_APPROVAL", handler);
            } else if ("KNOWLEDGE_DOCUMENT".equals(upper)) {
                normalizedHandlerMap.putIfAbsent("OA_KNOWLEDGE_DOCUMENT", handler);
                normalizedHandlerMap.putIfAbsent("OA_KNOWLEDGE", handler);
            }
            log.info("注册审批结果处理器: {} -> {}", key, handler.getClass().getSimpleName());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleApprovalResult(ApprovalResultDTO dto) {
        validate(dto);
        TenantBroker.runAs(dto.getTenantId(), tid -> {
            UserContext.setTenantId(tid);
            try {
                ApprovalResultHandler handler = resolveHandler(dto.getBusinessType());
                if (handler == null) {
                    throw new IllegalStateException("未找到业务类型对应的处理器: " + dto.getBusinessType());
                }
                String result = dto.getApprovalResult();
                if (WorkflowCallbackConstants.isPositive(result)) {
                    handler.handleApproved(dto);
                    return;
                }
                if (WorkflowCallbackConstants.isRejected(result)) {
                    handler.handleRejected(dto);
                    return;
                }
                if (WorkflowCallbackConstants.isClosedWithoutApproval(result)) {
                    handler.handleClosedWithoutApproval(dto);
                    return;
                }
                throw new IllegalArgumentException("不支持的审批结果: " + result);
            } finally {
                UserContext.setTenantId(null);
            }
        });
    }

    private ApprovalResultHandler resolveHandler(String businessType) {
        if (businessType == null) {
            return null;
        }
        ApprovalResultHandler exact = handlerMap.get(businessType);
        if (exact != null) {
            return exact;
        }
        String upper = businessType.trim().toUpperCase(Locale.ROOT);
        ApprovalResultHandler normalized = normalizedHandlerMap.get(upper);
        if (normalized != null) {
            return normalized;
        }
        if (upper.startsWith("OA_")) {
            return normalizedHandlerMap.get(upper.substring(3));
        }
        return null;
    }

    private void validate(ApprovalResultDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("审批结果 DTO 不能为空");
        }
        if (dto.getTenantId() == null) {
            throw new IllegalArgumentException("租户 ID 不能为空");
        }
        if (dto.getProcessInstanceId() == null || dto.getProcessInstanceId().isBlank()) {
            throw new IllegalArgumentException("流程实例 ID 不能为空");
        }
        if (dto.getBusinessType() == null || dto.getBusinessType().isBlank()) {
            throw new IllegalArgumentException("业务类型不能为空");
        }
        if (dto.getBusinessId() == null) {
            throw new IllegalArgumentException("业务 ID 不能为空");
        }
        if (!WorkflowCallbackConstants.isSupportedResult(dto.getApprovalResult())) {
            throw new IllegalArgumentException("不支持的审批终态结果，当前值: " + dto.getApprovalResult());
        }
    }
}
