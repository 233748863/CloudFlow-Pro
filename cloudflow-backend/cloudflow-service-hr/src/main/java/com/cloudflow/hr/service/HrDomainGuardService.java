package com.cloudflow.hr.service;

import com.cloudflow.common.audit.support.AuditSnapshotContext;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.holiday.api.HolidayCalendarService;
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.domain.dto.HrAuditSnapshot;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrAuditLogMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * HR 领域统一安全、脱敏、审计与日历缓存失效支撑服务。
 * 集中封装 HR 模块的权限校验、脱敏、审计与日历缓存失效等横切守卫逻辑。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HrDomainGuardService {

    private static final long DEFAULT_TENANT_ID = 100000L;
    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private static final Set<String> HIGH_SENSITIVE_ROLES = Set.of(
            "admin", "super_admin", "platform_admin", "hr_admin", "hr_manager", "hr_specialist"
    );

    private static final Set<String> MASK_COLUMNS = Set.of(
            "id_card", "id_number", "id_card_no", "identity_card", "identity_no",
            "bank_account", "bank_card", "bank_no", "card_no", "account_no",
            "salary", "base_salary", "monthly_salary", "actual_salary",
            "min_salary", "max_salary", "mid_salary", "total_salary",
            "salary_min", "salary_max",
            "salary_amount", "gross_salary", "net_salary",
            "bonus", "subsidy", "performance_pay",
            "tax_amount", "social_security_amount", "housing_fund_amount",
            "phone", "mobile", "telephone", "contact_phone", "receiver_phone", "applicant_external_phone",
            "email", "contact_email",
            "home_address", "address", "receiver_address",
            "base_amount", "amount"
    );

    private final HrAuditLogMapper auditLogMapper;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<HolidayCalendarService> holidayCalendarServiceProvider;

    public long currentTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            return tenantId;
        }
        tenantId = UserContext.getTenantId();
        return tenantId != null ? tenantId : DEFAULT_TENANT_ID;
    }

    public String currentUserName() {
        return StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system";
    }

    public boolean isPrivilegedUser() {
        Set<String> roles = UserContext.getRoles();
        if (roles == null || roles.isEmpty()) {
            return false;
        }
        for (String role : roles) {
            if (role != null && HIGH_SENSITIVE_ROLES.contains(role.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    public HrEmployeeReadScope employeeReadScope() {
        return HrEmployeeReadScope.from(
                isPrivilegedUser(),
                UserContext.getDsType(),
                UserContext.getUserId(),
                UserContext.getUserName(),
                UserContext.getDsDeptIds());
    }

    public void assertSensitiveCompWriteAllowed(String domainTable) {
        if (!isPrivilegedUser()) {
            throw new HrBusinessException(
                    "FORBIDDEN_SENSITIVE_WRITE",
                    "无权操作敏感薪税数据：" + domainTable + "，请联系 HR 管理员");
        }
    }

    public void invalidateHolidayAssignments() {
        HolidayCalendarService service = holidayCalendarServiceProvider.getIfAvailable();
        if (service != null) {
            service.invalidateAssignments();
        }
    }

    public void writeAuditLog(String tableName,
                              Long businessId,
                              String operationType,
                              Object beforeEntity,
                              Object afterEntity) {
        Map<String, Object> before = toSafeMap(beforeEntity);
        Map<String, Object> after = toSafeMap(afterEntity);
        Map<String, Object> safeBefore = maskMap(before);
        Map<String, Object> safeAfter = new LinkedHashMap<>(maskMap(after));
        List<String> hiddenChanges = new ArrayList<>();
        for (String field : safeAfter.keySet()) {
            if (!Objects.equals(before.get(field), after.get(field))
                    && Objects.equals(safeBefore.get(field), safeAfter.get(field))) {
                hiddenChanges.add(field);
            }
        }
        if (!hiddenChanges.isEmpty()) {
            safeAfter.put("changedSensitiveFields", List.copyOf(hiddenChanges));
        }
        AuditSnapshotContext.record(
                new HrAuditSnapshot(tableName, businessId, safeBefore),
                new HrAuditSnapshot(tableName, businessId, safeAfter));
        try {
            auditLogMapper.insertLog(
                    currentTenantId(),
                    tableName,
                    businessId,
                    operationType,
                    UserContext.getUserId(),
                    currentUserName(),
                    writeJsonSafely(safeBefore),
                    writeJsonSafely(safeAfter));
        } catch (Exception ex) {
            log.warn("写入HR审计日志失败: table={}, id={}, op={}", tableName, businessId, operationType, ex);
        }
    }

    public <T> T maskIfNotPrivileged(T source, Class<T> targetClass) {
        if (source == null || isPrivilegedUser()) {
            return source;
        }
        Map<String, Object> raw = toSafeMap(source);
        Map<String, Object> result = new LinkedHashMap<>(raw);
        for (Map.Entry<String, Object> entry : result.entrySet()) {
            Object value = entry.getValue();
            if (value == null) {
                continue;
            }
            String snake = camelToSnake(entry.getKey());
            if (!MASK_COLUMNS.contains(snake)) {
                continue;
            }
            if (value instanceof Number) {
                entry.setValue(null);
            } else if (value instanceof CharSequence) {
                entry.setValue(SensitiveUtils.maskByFieldName(snake, String.valueOf(value)));
            }
        }
        return objectMapper.convertValue(result, targetClass);
    }

    public Map<String, Object> maskMap(Map<String, Object> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> result = new LinkedHashMap<>(source);
        for (Map.Entry<String, Object> entry : result.entrySet()) {
            Object value = entry.getValue();
            if (!(value instanceof CharSequence) && !(value instanceof Number)) {
                continue;
            }
            String snake = camelToSnake(entry.getKey());
            if (MASK_COLUMNS.contains(snake)) {
                entry.setValue(SensitiveUtils.maskByFieldName(snake, String.valueOf(value)));
            }
        }
        return result;
    }

    private Map<String, Object> toSafeMap(Object obj) {
        if (obj == null) {
            return Map.of();
        }
        if (obj instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() != null) {
                    copy.put(String.valueOf(entry.getKey()), entry.getValue());
                }
            }
            return copy;
        }
        return objectMapper.convertValue(obj, MAP_TYPE);
    }

    private String writeJsonSafely(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }

    private String camelToSnake(String camel) {
        if (!StringUtils.hasText(camel)) {
            return "";
        }
        StringBuilder sb = new StringBuilder(camel.length() + 4);
        for (int i = 0; i < camel.length(); i++) {
            char ch = camel.charAt(i);
            if (Character.isUpperCase(ch)) {
                if (i > 0) {
                    sb.append('_');
                }
                sb.append(Character.toLowerCase(ch));
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }
}
