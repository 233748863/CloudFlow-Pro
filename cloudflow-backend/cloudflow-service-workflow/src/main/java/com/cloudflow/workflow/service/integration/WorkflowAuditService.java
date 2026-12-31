package com.cloudflow.workflow.service.integration;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.workflow.domain.entity.WfAuditLog;
import com.cloudflow.workflow.mapper.WfAuditLogMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 不可篡改合规审计日志记录服务（仅追加写入 wf_audit_log）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowAuditService {

    private final WfAuditLogMapper auditLogMapper;
    private final ObjectMapper objectMapper;

    public void record(String operationType, String targetType, String targetId,
                       String targetName, String reason, Object details) {
        record(operationType, targetType, targetId, targetName, reason, details, "SUCCESS", null);
    }

    public void record(String operationType, String targetType, String targetId,
                       String targetName, String reason, Object details,
                       String result, String errorMessage) {
        try {
            Long tenantId = TenantContext.getTenantId();
            if (tenantId == null) {
                tenantId = UserContext.getTenantId();
            }
            Long userId = UserContext.getUserId();
            String userName = UserContext.getUserName();

            WfAuditLog entry = new WfAuditLog();
            entry.setAuditId("aud_" + UUID.randomUUID().toString().replace("-", ""));
            entry.setTenantId(tenantId != null ? tenantId : 100000L);
            entry.setOperationType(operationType);
            entry.setTargetType(targetType);
            entry.setTargetId(targetId != null ? targetId : "-");
            entry.setTargetName(targetName);
            entry.setOperatorId(userId != null ? String.valueOf(userId) : "SYSTEM");
            entry.setOperatorName(userName != null && !userName.isBlank() ? userName : "系统");
            entry.setOperationReason(reason);
            entry.setOperationDetailsJson(details != null ? objectMapper.writeValueAsString(details) : null);
            entry.setOperationResult(result != null ? result : "SUCCESS");
            entry.setErrorMessage(errorMessage);
            entry.setIpAddress(resolveClientIp());
            entry.setCreateTime(LocalDateTime.now());
            auditLogMapper.insert(entry);
        } catch (Exception ex) {
            log.warn("[WorkflowAudit] 写入合规审计日志失败 op={} target={} err={}", operationType, targetId, ex.getMessage());
        }
    }

    private String resolveClientIp() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return "127.0.0.1";
        }
        HttpServletRequest request = attrs.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
