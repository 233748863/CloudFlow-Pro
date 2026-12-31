package com.cloudflow.workflow.service.form;

import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.FormItemDef;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.SerialRule;
import com.cloudflow.workflow.domain.entity.WfSequence;
import com.cloudflow.workflow.mapper.WfSequenceMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 原子流水号发号服务（支撑 serial-no 控件按日/月/年/永久归零，高并发严格不重号）。
 */
@Service
@RequiredArgsConstructor
public class FormSequenceService {

    private final WfSequenceMapper sequenceMapper;
    private final FormSchemaValidator schemaValidator;

    @Transactional(rollbackFor = Exception.class)
    public void populateSerialFields(Long tenantId, String formKey, FormSchemaDsl schema, Map<String, Object> formData) {
        if (schema == null || formData == null) {
            return;
        }
        List<FormItemDef> items = schemaValidator.flattenInputItems(schema);
        for (FormItemDef item : items) {
            if (!"serial-no".equalsIgnoreCase(item.getType()) || item.getId() == null) {
                continue;
            }
            Object existing = formData.get(item.getId());
            if (existing != null && !String.valueOf(existing).isBlank()) {
                continue;
            }
            String seqKey = "form:" + (formKey != null ? formKey : "default") + ":" + item.getId();
            String value = nextSerial(tenantId, seqKey, item.getSerialRule());
            formData.put(item.getId(), value);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public String nextProcessNo(Long tenantId, String processKey) {
        SerialRule rule = new SerialRule();
        rule.setPrefix("WF-");
        rule.setDatePattern("YYYYMMDD");
        rule.setDigits(4);
        rule.setResetCycle("DAILY");
        return nextSerial(tenantId, "process:" + processKey, rule);
    }

    @Transactional(rollbackFor = Exception.class)
    public String nextSerial(Long tenantId, String seqKey, SerialRule rule) {
        SerialRule effective = rule != null ? rule : new SerialRule();
        LocalDate today = LocalDate.now();
        String periodKey = computePeriodKey(effective.getResetCycle(), today);
        long nextVal = acquireNextVal(tenantId, seqKey, periodKey);

        String prefix = effective.getPrefix() != null ? effective.getPrefix() : "";
        String datePart = formatDatePattern(effective.getDatePattern(), today);
        int digits = effective.getDigits() != null && effective.getDigits() > 0
                ? Math.min(effective.getDigits(), 10) : 4;
        String numPart = String.format("%0" + digits + "d", nextVal);
        return prefix + datePart + numPart;
    }

    private long acquireNextVal(Long tenantId, String seqKey, String periodKey) {
        WfSequence seq = sequenceMapper.selectForUpdate(tenantId, seqKey, periodKey);
        if (seq == null) {
            WfSequence fresh = new WfSequence();
            fresh.setTenantId(tenantId);
            fresh.setSeqKey(seqKey);
            fresh.setPeriodKey(periodKey);
            fresh.setCurrentVal(1L);
            fresh.setLockVersion(0);
            fresh.setUpdateTime(LocalDateTime.now());
            try {
                sequenceMapper.insert(fresh);
                return 1L;
            } catch (DuplicateKeyException dup) {
                seq = sequenceMapper.selectForUpdate(tenantId, seqKey, periodKey);
            }
        }
        sequenceMapper.incrementValue(seq.getId());
        return seq.getCurrentVal() + 1L;
    }

    private String computePeriodKey(String resetCycle, LocalDate date) {
        String cycle = resetCycle == null ? "DAILY" : resetCycle.trim().toUpperCase(Locale.ROOT);
        return switch (cycle) {
            case "MONTHLY" -> date.format(DateTimeFormatter.ofPattern("yyyyMM"));
            case "YEARLY" -> date.format(DateTimeFormatter.ofPattern("yyyy"));
            case "ALL", "NEVER" -> "ALL";
            default -> date.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        };
    }

    private String formatDatePattern(String pattern, LocalDate date) {
        if (pattern == null || pattern.isBlank() || "NONE".equalsIgnoreCase(pattern)) {
            return "";
        }
        String javaPattern = pattern.replace("YYYY", "yyyy").replace("DD", "dd");
        try {
            return date.format(DateTimeFormatter.ofPattern(javaPattern));
        } catch (Exception ignored) {
            return date.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        }
    }
}
