package com.cloudflow.auth.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.auth.domain.BusinessRule;
import com.cloudflow.auth.domain.BusinessRuleHitRecord;
import com.cloudflow.auth.domain.BusinessRuleVersion;
import com.cloudflow.auth.domain.dto.BusinessRuleHitRecordCreateDTO;
import com.cloudflow.auth.domain.dto.RuleEvaluateRequestDTO;
import com.cloudflow.auth.domain.vo.BusinessRuleHitRecordVO;
import com.cloudflow.auth.domain.vo.BusinessRuleVO;
import com.cloudflow.auth.domain.vo.BusinessRuleVersionVO;
import com.cloudflow.auth.domain.vo.PublishedRuleVO;
import com.cloudflow.auth.domain.vo.RuleEvaluateResultVO;
import com.cloudflow.auth.mapper.BusinessRuleHitRecordMapper;
import com.cloudflow.auth.mapper.BusinessRuleMapper;
import com.cloudflow.auth.mapper.BusinessRuleVersionMapper;
import com.cloudflow.auth.service.IBusinessRuleService;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.utils.SecurityUtils;
import com.cloudflow.common.tenant.TenantBroker;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 业务规则服务实现（统一大小写归一化、100% XML 驱动、enabled=1 强校验）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessRuleServiceImpl extends ServiceImpl<BusinessRuleMapper, BusinessRule>
        implements IBusinessRuleService {

    private static final Long DEFAULT_TENANT_ID = 100000L;
    private static final Set<String> ALLOWED_EFFECTS = Set.of("BLOCK", "ALERT", "WARN", "PASS");
    private static final Set<String> ALLOWED_HIT_RESULTS = Set.of("BLOCK", "ALERT", "WARN", "PASS", "BYPASSED");
    private static final Set<String> ALLOWED_VERSION_STATUS = Set.of("DRAFT", "PUBLISHED", "ARCHIVED");

    private final BusinessRuleVersionMapper versionMapper;
    private final BusinessRuleHitRecordMapper hitRecordMapper;
    private final ObjectMapper objectMapper;

    @Override
    public PageResult<BusinessRuleVO> selectRulePage(String module, String ruleCode, Integer enabled, PageQuery pageQuery) {
        PageQuery effective = pageQuery == null ? new PageQuery() : pageQuery;
        Page<BusinessRule> result = queryPage(module, ruleCode, enabled, effective.getPageNum(), effective.getPageSize());
        List<BusinessRuleVO> items = result.getRecords().stream().map(this::toRuleVO).collect(Collectors.toList());
        return PageResult.of(items, result.getTotal(), effective.getPageNum(), effective.getPageSize());
    }

    @Override
    public BusinessRuleVO selectRuleVOById(Long id) {
        BusinessRule rule = getById(id);
        return rule == null ? null : toRuleVO(rule);
    }

    @Override
    public BusinessRuleVO getEffectiveRuleVO(String ruleCode, String module) {
        BusinessRule rule = resolveEffectiveRule(ruleCode, module);
        return rule == null ? null : toRuleVO(rule);
    }

    @Override
    public PageResult<BusinessRuleVersionVO> selectVersionPage(Long ruleId, String ruleCode, String status, PageQuery pageQuery) {
        PageQuery effective = pageQuery == null ? new PageQuery() : pageQuery;
        Page<BusinessRuleVersion> result = queryVersions(ruleId, ruleCode, status, effective.getPageNum(), effective.getPageSize());
        List<BusinessRuleVersionVO> items = result.getRecords().stream().map(this::toVersionVO).collect(Collectors.toList());
        return PageResult.of(items, result.getTotal(), effective.getPageNum(), effective.getPageSize());
    }

    @Override
    public PageResult<BusinessRuleHitRecordVO> selectHitRecordPage(String ruleCode, String businessType, String hitResult,
                                                                   boolean deduplicate, PageQuery pageQuery) {
        PageQuery effective = pageQuery == null ? new PageQuery() : pageQuery;
        Page<BusinessRuleHitRecord> result = queryHitRecords(ruleCode, businessType, hitResult,
                effective.getPageNum(), effective.getPageSize(), deduplicate);
        List<BusinessRuleHitRecordVO> items = result.getRecords().stream().map(this::toHitVO).collect(Collectors.toList());
        return PageResult.of(items, result.getTotal(), effective.getPageNum(), effective.getPageSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BusinessRuleVersionVO createDraftVO(BusinessRule rule) {
        return toVersionVO(createDraft(rule, null));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BusinessRuleVersionVO createDraftVO(BusinessRule rule, String conditionExpression) {
        return toVersionVO(createDraft(rule, conditionExpression));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RuleEvaluateResultVO evaluateRule(RuleEvaluateRequestDTO request) {
        String normalizedModule = trimUpper(request.getModule());
        BusinessRule rule = resolveEffectiveRule(request.getRuleCode(), normalizedModule);
        if (rule == null) {
            return RuleEvaluateResultVO.builder()
                    .matched(false)
                    .blocked(false)
                    .warning(false)
                    .module(normalizedModule)
                    .ruleCode(request.getRuleCode())
                    .actualValue(request.getActualValue())
                    .effect("PASS")
                    .message("未命中已启用规则")
                    .build();
        }
        BigDecimal threshold = rule.getThresholdValue() == null ? BigDecimal.ZERO : rule.getThresholdValue();
        BigDecimal actual = request.getActualValue() == null ? BigDecimal.ZERO : request.getActualValue();
        String conditionExpr = resolvePublishedConditionExpression(rule);
        boolean exceeded;
        String evalDetail;
        if (StringUtils.hasText(conditionExpr)) {
            exceeded = evaluateConditionExpression(conditionExpr, request.getContext(), actual);
            evalDetail = exceeded ? ("命中多条件规则：" + rule.getRuleName()) : "未满足多条件规则";
        } else {
            exceeded = actual.compareTo(threshold) >= 0;
            evalDetail = exceeded ? ("命中规则：" + rule.getRuleName()) : "未超过阈值";
        }
        String effect = exceeded ? rule.getEffect() : "PASS";
        boolean blocked = exceeded && "BLOCK".equalsIgnoreCase(effect);
        boolean warning = exceeded && ("WARN".equalsIgnoreCase(effect) || "ALERT".equalsIgnoreCase(effect));

        if (Boolean.TRUE.equals(request.getRecordHit()) && exceeded) {
            BusinessRuleHitRecordCreateDTO hitDto = new BusinessRuleHitRecordCreateDTO();
            hitDto.setRuleCode(rule.getRuleCode());
            hitDto.setBusinessType(request.getBusinessType());
            hitDto.setBusinessId(request.getBusinessId());
            hitDto.setThresholdValue(threshold);
            hitDto.setActualValue(actual);
            hitDto.setEffect(effect);
            hitDto.setHitResult(effect);
            recordInnerHit(hitDto);
        }

        return RuleEvaluateResultVO.builder()
                .matched(exceeded)
                .blocked(blocked)
                .warning(warning)
                .module(rule.getModule())
                .ruleCode(rule.getRuleCode())
                .ruleName(rule.getRuleName())
                .thresholdValue(threshold)
                .actualValue(actual)
                .effect(effect)
                .message(evalDetail)
                .build();
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<PublishedRuleVO> getPublishedHrAdvancePolicy(boolean payrollDeduction) {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null || tenantId <= 0) {
            throw new IllegalArgumentException("缺少可信租户");
        }
        List<String> codes = payrollDeduction
                ? List.of("hr.advance.salary.multiplier", "hr.advance.payroll.maximumNetRatio", "hr.advance.payroll.minimumNetAmount")
                : List.of("hr.advance.salary.multiplier");
        return codes.stream().map(code -> resolvePublishedHrAdvanceRule(tenantId, code)).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recordInnerHit(BusinessRuleHitRecordCreateDTO dto) {
        Long tenantId = resolveTenantId();
        if (dto == null || !StringUtils.hasText(dto.getRuleCode())) {
            throw new IllegalArgumentException("规则命中记录缺少规则编码");
        }
        String effect = StringUtils.hasText(dto.getEffect()) ? dto.getEffect().trim().toUpperCase() : "PASS";
        if (!ALLOWED_EFFECTS.contains(effect)) {
            throw new IllegalArgumentException("规则效果无效: " + effect);
        }
        String hitResult = StringUtils.hasText(dto.getHitResult()) ? dto.getHitResult().trim().toUpperCase() : effect;
        if (!ALLOWED_HIT_RESULTS.contains(hitResult)) {
            throw new IllegalArgumentException("规则命中结果无效: " + hitResult);
        }
        BigDecimal threshold = dto.getThresholdValue() == null ? BigDecimal.ZERO : dto.getThresholdValue();
        BigDecimal actual = dto.getActualValue() == null ? BigDecimal.ZERO : dto.getActualValue();
        String businessType = trimUpper(dto.getBusinessType());

        if (dto.getBusinessId() != null && StringUtils.hasText(businessType)) {
            BusinessRuleHitRecord latest = hitRecordMapper.selectLatestByBusiness(
                    tenantId, dto.getRuleCode().trim(), businessType, dto.getBusinessId());
            if (latest != null
                    && Objects.equals(effect, latest.getEffect())
                    && Objects.equals(hitResult, latest.getHitResult())
                    && latest.getThresholdValue() != null && threshold.compareTo(latest.getThresholdValue()) == 0
                    && latest.getActualValue() != null && actual.compareTo(latest.getActualValue()) == 0) {
                return;
            }
        }

        BusinessRuleHitRecord record = new BusinessRuleHitRecord();
        record.setTenantId(tenantId);
        record.setRuleCode(dto.getRuleCode().trim());
        record.setBusinessType(businessType);
        record.setBusinessId(dto.getBusinessId());
        record.setThresholdValue(threshold);
        record.setActualValue(actual);
        record.setEffect(effect);
        record.setHitResult(hitResult);
        if (!recordHit(record)) {
            throw new IllegalStateException("规则命中记录保存失败");
        }
    }

    @Override
    public Page<BusinessRule> queryPage(String module, String ruleCode, Integer enabled, Integer pageNum, Integer pageSize) {
        Page<BusinessRule> page = new Page<>(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize);
        return this.baseMapper.selectRulePage(page, trimUpper(module), ruleCode, enabled);
    }

    @Override
    public BusinessRule getEffectiveRule(String ruleCode) {
        return resolveEffectiveRule(ruleCode, null);
    }

    private BusinessRule resolveEffectiveRule(String ruleCode, String module) {
        if (!StringUtils.hasText(ruleCode)) {
            return null;
        }
        Long tenantId = resolveTenantId();
        List<Long> tenantIds = Stream.of(tenantId, DEFAULT_TENANT_ID, 0L)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        List<BusinessRule> rules = TenantBroker.applyWithoutTenant(
                ignore -> this.baseMapper.selectEffectiveCandidates(ruleCode.trim(), trimUpper(module), tenantIds));
        return rules.stream()
                .sorted(Comparator
                        .comparingInt((BusinessRule rule) -> tenantRank(rule.getTenantId(), tenantId))
                        .thenComparing(rule -> rule.getPriority() == null ? Integer.MAX_VALUE : rule.getPriority())
                        .thenComparing(rule -> rule.getId() == null ? Long.MAX_VALUE : rule.getId()))
                .findFirst()
                .orElse(null);
    }

    private PublishedRuleVO resolvePublishedHrAdvanceRule(Long tenantId, String code) {
        BusinessRule rule = resolveEffectiveRule(code, "HR");
        if (rule == null || rule.getId() == null || !Integer.valueOf(1).equals(rule.getEnabled())
                || !"BLOCK".equals(rule.getEffect()) || rule.getThresholdValue() == null) {
            throw new IllegalArgumentException("借款规则尚未核定并启用：" + code);
        }
        List<BusinessRuleVersion> published = TenantBroker.applyWithoutTenant(
                ignore -> versionMapper.selectPublishedByRule(rule.getTenantId(), rule.getId()));
        if (published.size() != 1) {
            throw new IllegalArgumentException("借款规则缺少唯一已发布版本：" + code);
        }
        BusinessRuleVersion version = published.get(0);
        if (!Objects.equals(version.getTenantId(), rule.getTenantId()) || !Objects.equals(version.getRuleId(), rule.getId())
                || !code.equals(version.getRuleCode()) || !"PUBLISHED".equals(version.getStatus())
                || version.getVersionNo() == null || version.getVersionNo() < 1 || version.getPublishedTime() == null
                || !Objects.equals(rule.getEnabled(), version.getEnabled()) || !Objects.equals(rule.getEffect(), version.getEffect())
                || version.getThresholdValue() == null || rule.getThresholdValue().compareTo(version.getThresholdValue()) != 0) {
            throw new IllegalArgumentException("借款规则与已发布版本不一致：" + code);
        }
        return new PublishedRuleVO(rule.getId(), rule.getTenantId(), code, version.getVersionNo(), rule.getThresholdValue());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createRule(BusinessRule rule) {
        return createRule(rule, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createRule(BusinessRule rule, String conditionExpression) {
        normalizeRule(rule, true);
        String normalizedExpr = normalizeConditionExpression(conditionExpression);
        ensureRuleCodeUnique(rule);
        boolean saved = save(rule);
        if (saved) {
            BusinessRuleVersion version = buildVersion(rule, "PUBLISHED", normalizedExpr);
            version.setVersionNo(1);
            version.setPublisherName(resolveUserName());
            version.setPublishedTime(LocalDateTime.now());
            versionMapper.insert(version);
        }
        return saved;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateRule(BusinessRule rule) {
        createDraft(rule, null);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BusinessRuleVersion createDraft(BusinessRule rule) {
        return createDraft(rule, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BusinessRuleVersion createDraft(BusinessRule rule, String conditionExpression) {
        if (rule == null || rule.getId() == null) {
            throw new IllegalArgumentException("规则ID不能为空");
        }
        BusinessRule existing = getById(rule.getId());
        if (existing == null) {
            throw new IllegalArgumentException("业务规则不存在");
        }
        BusinessRule draftRule = copyEditableFields(existing, rule);
        normalizeRule(draftRule, false);
        String effectiveExpr = conditionExpression == null
                ? resolvePublishedConditionExpression(existing)
                : normalizeConditionExpression(conditionExpression);
        ensureRuleCodeUnique(draftRule);
        BusinessRuleVersion version = buildVersion(draftRule, "DRAFT", effectiveExpr);
        version.setVersionNo(nextVersionNo(existing.getId()));
        versionMapper.insert(version);
        return version;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean publishVersion(Long versionId) {
        if (versionId == null) {
            throw new IllegalArgumentException("版本ID不能为空");
        }
        BusinessRuleVersion version = versionMapper.selectById(versionId);
        if (version == null) {
            throw new IllegalArgumentException("规则版本不存在");
        }
        if (!"DRAFT".equals(version.getStatus())) {
            throw new IllegalArgumentException("只有草稿版本可以发布");
        }
        BusinessRule rule = getById(version.getRuleId());
        if (rule == null) {
            throw new IllegalArgumentException("业务规则不存在");
        }
        String versionExpr = extractConditionExpression(version.getSnapshotJson());
        applyVersion(rule, version);
        rule.setUpdateBy(resolveUserName());
        rule.setUpdateTime(LocalDateTime.now());
        updateById(rule);
        version.setStatus("PUBLISHED");
        version.setPublisherName(resolveUserName());
        version.setPublishedTime(LocalDateTime.now());
        version.setUpdateBy(resolveUserName());
        version.setUpdateTime(LocalDateTime.now());
        version.setSnapshotJson(toSnapshotJson(rule, versionExpr));
        versionMapper.updateById(version);
        archiveOtherPublishedVersions(rule.getId(), version.getId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean rollbackToVersion(Long ruleId, Long versionId) {
        if (ruleId == null || versionId == null) {
            throw new IllegalArgumentException("规则ID和版本ID不能为空");
        }
        BusinessRule rule = getById(ruleId);
        BusinessRuleVersion source = versionMapper.selectById(versionId);
        if (rule == null || source == null || !ruleId.equals(source.getRuleId())) {
            throw new IllegalArgumentException("规则版本不存在");
        }
        String sourceExpr = extractConditionExpression(source.getSnapshotJson());
        applyVersion(rule, source);
        rule.setUpdateBy(resolveUserName());
        rule.setUpdateTime(LocalDateTime.now());
        updateById(rule);
        BusinessRuleVersion rollback = buildVersion(rule, "PUBLISHED", sourceExpr);
        rollback.setVersionNo(nextVersionNo(ruleId));
        rollback.setPublisherName(resolveUserName());
        rollback.setPublishedTime(LocalDateTime.now());
        rollback.setRemark(appendRollbackRemark(source));
        rollback.setSnapshotJson(toSnapshotJson(rule, sourceExpr));
        versionMapper.insert(rollback);
        archiveOtherPublishedVersions(ruleId, rollback.getId());
        return true;
    }

    @Override
    public Page<BusinessRuleVersion> queryVersions(Long ruleId, String ruleCode, String status, Integer pageNum, Integer pageSize) {
        String normalizedStatus = StringUtils.hasText(status) ? normalizeStatus(status) : null;
        Page<BusinessRuleVersion> page = new Page<>(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize);
        return versionMapper.selectVersionPage(page, ruleId, ruleCode, normalizedStatus);
    }

    @Override
    public Page<BusinessRuleHitRecord> queryHitRecords(String ruleCode, String businessType, String hitResult, Integer pageNum, Integer pageSize) {
        return queryHitRecords(ruleCode, businessType, hitResult, pageNum, pageSize, false);
    }

    @Override
    public Page<BusinessRuleHitRecord> queryHitRecords(String ruleCode, String businessType, String hitResult, Integer pageNum, Integer pageSize, boolean deduplicate) {
        Page<BusinessRuleHitRecord> page = new Page<>(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize);
        if (deduplicate) {
            return hitRecordMapper.selectDeduplicatedPage(page, ruleCode, trimUpper(businessType), trimUpper(hitResult));
        }
        return hitRecordMapper.selectHitRecordPage(page, ruleCode, trimUpper(businessType), trimUpper(hitResult));
    }

    @Override
    public boolean recordHit(BusinessRuleHitRecord record) {
        if (record == null || !StringUtils.hasText(record.getRuleCode())) {
            return false;
        }
        record.setRuleCode(record.getRuleCode().trim());
        record.setBusinessType(trimUpper(record.getBusinessType()));
        record.setEffect(StringUtils.hasText(record.getEffect()) ? record.getEffect().trim().toUpperCase() : "PASS");
        if (!ALLOWED_EFFECTS.contains(record.getEffect())) {
            record.setEffect("PASS");
        }
        record.setHitResult(StringUtils.hasText(record.getHitResult()) ? record.getHitResult().trim().toUpperCase() : record.getEffect());
        if (record.getTenantId() == null) {
            record.setTenantId(resolveTenantId());
        }
        if (record.getThresholdValue() == null) {
            record.setThresholdValue(BigDecimal.ZERO);
        }
        if (record.getActualValue() == null) {
            record.setActualValue(BigDecimal.ZERO);
        }
        record.setCreatedTime(LocalDateTime.now());
        return hitRecordMapper.insert(record) > 0;
    }

    @Override
    public boolean setEnabled(Long id, Integer enabled) {
        if (id == null) {
            throw new IllegalArgumentException("规则ID不能为空");
        }
        if (enabled == null || (enabled != 0 && enabled != 1)) {
            throw new IllegalArgumentException("启停状态只能为0或1");
        }
        BusinessRule existing = getById(id);
        if (existing == null) {
            throw new IllegalArgumentException("业务规则不存在");
        }
        BusinessRule rule = new BusinessRule();
        rule.setId(id);
        rule.setEnabled(enabled);
        rule.setUpdateBy(resolveUserName());
        rule.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(rule);
        if (updated) {
            existing.setEnabled(enabled);
            BusinessRuleVersion version = buildVersion(existing, "PUBLISHED", null);
            version.setVersionNo(nextVersionNo(id));
            version.setPublisherName(resolveUserName());
            version.setPublishedTime(LocalDateTime.now());
            version.setRemark("规则启停：" + (enabled == 1 ? "启用" : "停用"));
            versionMapper.insert(version);
            archiveOtherPublishedVersions(id, version.getId());
        }
        return updated;
    }

    private BusinessRule copyEditableFields(BusinessRule existing, BusinessRule patch) {
        BusinessRule rule = new BusinessRule();
        rule.setId(existing.getId());
        rule.setTenantId(patch.getTenantId() == null ? existing.getTenantId() : patch.getTenantId());
        rule.setRuleCode(StringUtils.hasText(patch.getRuleCode()) ? patch.getRuleCode() : existing.getRuleCode());
        rule.setRuleName(StringUtils.hasText(patch.getRuleName()) ? patch.getRuleName() : existing.getRuleName());
        rule.setModule(StringUtils.hasText(patch.getModule()) ? patch.getModule() : existing.getModule());
        rule.setThresholdValue(patch.getThresholdValue() == null ? existing.getThresholdValue() : patch.getThresholdValue());
        rule.setEffect(StringUtils.hasText(patch.getEffect()) ? patch.getEffect() : existing.getEffect());
        rule.setEnabled(patch.getEnabled() == null ? existing.getEnabled() : patch.getEnabled());
        rule.setPriority(patch.getPriority() == null ? existing.getPriority() : patch.getPriority());
        rule.setRemark(patch.getRemark() == null ? existing.getRemark() : patch.getRemark());
        rule.setCreateBy(existing.getCreateBy());
        rule.setCreateTime(existing.getCreateTime());
        return rule;
    }

    private BusinessRuleVersion buildVersion(BusinessRule rule, String status, String conditionExpression) {
        BusinessRuleVersion version = new BusinessRuleVersion();
        version.setTenantId(rule.getTenantId());
        version.setRuleId(rule.getId());
        version.setRuleCode(rule.getRuleCode());
        version.setThresholdValue(rule.getThresholdValue());
        version.setEffect(rule.getEffect());
        version.setEnabled(rule.getEnabled());
        version.setPriority(rule.getPriority());
        version.setRemark(rule.getRemark());
        version.setStatus(normalizeStatus(status));
        version.setSnapshotJson(toSnapshotJson(rule, conditionExpression));
        version.setCreateBy(resolveUserName());
        version.setCreateTime(LocalDateTime.now());
        version.setUpdateBy(resolveUserName());
        version.setUpdateTime(LocalDateTime.now());
        return version;
    }

    private void applyVersion(BusinessRule rule, BusinessRuleVersion version) {
        rule.setThresholdValue(version.getThresholdValue());
        rule.setEffect(version.getEffect());
        rule.setEnabled(version.getEnabled());
        rule.setPriority(version.getPriority());
        rule.setRemark(version.getRemark());
    }

    private Integer nextVersionNo(Long ruleId) {
        Integer maxVersion = versionMapper.selectMaxVersionNo(ruleId);
        return maxVersion == null ? 1 : maxVersion + 1;
    }

    private void archiveOtherPublishedVersions(Long ruleId, Long keepVersionId) {
        versionMapper.archiveOtherPublished(ruleId, keepVersionId, resolveUserName(), LocalDateTime.now());
    }

    private String appendRollbackRemark(BusinessRuleVersion source) {
        String base = StringUtils.hasText(source.getRemark()) ? source.getRemark() : "";
        String suffix = "回滚自版本 v" + source.getVersionNo();
        return base.isBlank() ? suffix : base + "；" + suffix;
    }

    private String toSnapshotJson(BusinessRule rule, String conditionExpression) {
        try {
            com.fasterxml.jackson.databind.node.ObjectNode node = objectMapper.valueToTree(rule);
            if (conditionExpression != null) {
                node.put("conditionExpression", conditionExpression);
            }
            return objectMapper.writeValueAsString(node);
        } catch (JsonProcessingException e) {
            log.warn("序列化规则快照失败，ruleCode={}", rule.getRuleCode(), e);
            return "{}";
        }
    }

    private String normalizeStatus(String status) {
        String value = StringUtils.hasText(status) ? status.trim().toUpperCase() : "DRAFT";
        if (!ALLOWED_VERSION_STATUS.contains(value)) {
            throw new IllegalArgumentException("版本状态仅支持DRAFT/PUBLISHED/ARCHIVED");
        }
        return value;
    }

    private String trimUpper(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : null;
    }

    private void normalizeRule(BusinessRule rule, boolean created) {
        if (rule == null) {
            throw new IllegalArgumentException("业务规则不能为空");
        }
        if (!StringUtils.hasText(rule.getRuleCode())) {
            throw new IllegalArgumentException("规则编码不能为空");
        }
        if (!StringUtils.hasText(rule.getRuleName())) {
            throw new IllegalArgumentException("规则名称不能为空");
        }
        if (!StringUtils.hasText(rule.getModule())) {
            throw new IllegalArgumentException("所属模块不能为空");
        }
        rule.setRuleCode(rule.getRuleCode().trim());
        rule.setModule(rule.getModule().trim().toUpperCase());
        rule.setEffect(StringUtils.hasText(rule.getEffect()) ? rule.getEffect().trim().toUpperCase() : "WARN");
        if (!ALLOWED_EFFECTS.contains(rule.getEffect())) {
            throw new IllegalArgumentException("规则效果仅支持BLOCK/ALERT/WARN/PASS");
        }
        if (rule.getEnabled() == null) {
            rule.setEnabled(1);
        }
        if (rule.getEnabled() != 0 && rule.getEnabled() != 1) {
            throw new IllegalArgumentException("启停状态只能为0或1");
        }
        if (rule.getPriority() == null) {
            rule.setPriority(100);
        }
        if (rule.getTenantId() == null) {
            rule.setTenantId(resolveTenantId());
        }
        LocalDateTime now = LocalDateTime.now();
        if (created) {
            rule.setCreateBy(resolveUserName());
            rule.setCreateTime(now);
        }
        rule.setUpdateBy(resolveUserName());
        rule.setUpdateTime(now);
    }

    private void ensureRuleCodeUnique(BusinessRule rule) {
        Long count = this.baseMapper.countByTenantAndRuleCode(rule.getTenantId(), rule.getRuleCode(), rule.getId());
        if (count != null && count > 0) {
            throw new IllegalArgumentException("当前租户已存在规则编码：" + rule.getRuleCode());
        }
    }

    private int tenantRank(Long ruleTenantId, Long tenantId) {
        if (ruleTenantId == null) {
            return 3;
        }
        if (ruleTenantId.equals(tenantId)) {
            return 0;
        }
        if (ruleTenantId.equals(DEFAULT_TENANT_ID)) {
            return 1;
        }
        if (ruleTenantId == 0L) {
            return 2;
        }
        return 3;
    }

    private Long resolveTenantId() {
        return SecurityUtils.getTenantId() == null ? DEFAULT_TENANT_ID : SecurityUtils.getTenantId();
    }

    private String resolveUserName() {
        return StringUtils.hasText(SecurityUtils.getUsername()) ? SecurityUtils.getUsername() : "system";
    }

    private String normalizeConditionExpression(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            JsonNode root = objectMapper.readTree(trimmed);
            if (root == null || !root.isObject()) {
                throw new IllegalArgumentException("多条件表达式必须是JSON对象");
            }
            JsonNode conditions = root.path("conditions");
            if (!conditions.isArray() || conditions.isEmpty()) {
                return null;
            }
            return objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("多条件表达式JSON格式非法：" + e.getOriginalMessage());
        }
    }

    private String resolvePublishedConditionExpression(BusinessRule rule) {
        if (rule == null || rule.getId() == null) {
            return null;
        }
        Long tenantId = rule.getTenantId() == null ? resolveTenantId() : rule.getTenantId();
        List<BusinessRuleVersion> published = TenantBroker.applyWithoutTenant(
                ignore -> versionMapper.selectPublishedByRule(tenantId, rule.getId()));
        if (published == null || published.isEmpty()) {
            return null;
        }
        return extractConditionExpression(published.get(0).getSnapshotJson());
    }

    private String extractConditionExpression(String snapshotJson) {
        if (!StringUtils.hasText(snapshotJson)) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(snapshotJson);
            JsonNode expr = node.path("conditionExpression");
            if (expr.isTextual() && StringUtils.hasText(expr.asText())) {
                return expr.asText();
            }
            if (expr.isObject()) {
                return objectMapper.writeValueAsString(expr);
            }
            return null;
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private boolean evaluateConditionExpression(String conditionExpr, Map<String, Object> context, BigDecimal actualValue) {
        try {
            JsonNode root = objectMapper.readTree(conditionExpr);
            String logic = root.path("logic").asText("AND").trim().toUpperCase();
            JsonNode conditions = root.path("conditions");
            if (!conditions.isArray() || conditions.isEmpty()) {
                return false;
            }
            boolean isOr = "OR".equals(logic);
            for (JsonNode cond : conditions) {
                boolean passed = evaluateSingleCondition(cond, context, actualValue);
                if (isOr && passed) {
                    return true;
                }
                if (!isOr && !passed) {
                    return false;
                }
            }
            return !isOr;
        } catch (JsonProcessingException e) {
            log.warn("解析规则多条件表达式失败", e);
            return false;
        }
    }

    private boolean evaluateSingleCondition(JsonNode cond, Map<String, Object> context, BigDecimal actualValue) {
        String field = cond.path("field").asText("").trim();
        String op = cond.path("op").asText(">=").trim().toUpperCase();
        String expectedRaw = cond.path("value").isValueNode() ? cond.path("value").asText("") : "";
        Object actualObj = context == null ? null : context.get(field);
        if (actualObj == null && ("actualValue".equalsIgnoreCase(field) || "amount".equalsIgnoreCase(field) || "value".equalsIgnoreCase(field))) {
            actualObj = actualValue;
        }
        if (actualObj == null) {
            return "NEQ".equals(op) || "!=".equals(op);
        }
        String actualStr = String.valueOf(actualObj).trim();
        if ("CONTAINS".equals(op)) {
            return actualStr.toLowerCase().contains(expectedRaw.trim().toLowerCase());
        }
        if ("IN".equals(op)) {
            List<String> items = Arrays.stream(expectedRaw.split(","))
                    .map(String::trim)
                    .filter(StringUtils::hasText)
                    .toList();
            return items.stream().anyMatch(item -> item.equalsIgnoreCase(actualStr));
        }
        BigDecimal actualNum = tryDecimal(actualStr);
        BigDecimal expectedNum = tryDecimal(expectedRaw);
        if (actualNum != null && expectedNum != null) {
            int cmp = actualNum.compareTo(expectedNum);
            return switch (op) {
                case "GT", ">" -> cmp > 0;
                case "GTE", ">=" -> cmp >= 0;
                case "LT", "<" -> cmp < 0;
                case "LTE", "<=" -> cmp <= 0;
                case "EQ", "=", "==" -> cmp == 0;
                case "NEQ", "!=" -> cmp != 0;
                default -> cmp >= 0;
            };
        }
        int cmp = actualStr.compareToIgnoreCase(expectedRaw.trim());
        return switch (op) {
            case "EQ", "=", "==" -> cmp == 0;
            case "NEQ", "!=" -> cmp != 0;
            case "GT", ">" -> cmp > 0;
            case "GTE", ">=" -> cmp >= 0;
            case "LT", "<" -> cmp < 0;
            case "LTE", "<=" -> cmp <= 0;
            default -> false;
        };
    }

    private BigDecimal tryDecimal(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private BusinessRuleVO toRuleVO(BusinessRule entity) {
        BusinessRuleVO vo = new BusinessRuleVO();
        vo.setId(entity.getId());
        vo.setTenantId(entity.getTenantId());
        vo.setRuleCode(entity.getRuleCode());
        vo.setRuleName(entity.getRuleName());
        vo.setModule(entity.getModule());
        vo.setThresholdValue(entity.getThresholdValue());
        vo.setEffect(entity.getEffect());
        vo.setEnabled(entity.getEnabled());
        vo.setPriority(entity.getPriority());
        vo.setRemark(entity.getRemark());
        vo.setConditionExpression(resolvePublishedConditionExpression(entity));
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private BusinessRuleVersionVO toVersionVO(BusinessRuleVersion entity) {
        BusinessRuleVersionVO vo = new BusinessRuleVersionVO();
        vo.setId(entity.getId());
        vo.setRuleId(entity.getRuleId());
        vo.setRuleCode(entity.getRuleCode());
        vo.setVersionNo(entity.getVersionNo());
        vo.setThresholdValue(entity.getThresholdValue());
        vo.setEffect(entity.getEffect());
        vo.setEnabled(entity.getEnabled());
        vo.setPriority(entity.getPriority());
        vo.setRemark(entity.getRemark());
        vo.setStatus(entity.getStatus());
        vo.setPublisherName(entity.getPublisherName());
        vo.setPublishedTime(entity.getPublishedTime());
        vo.setSnapshotJson(entity.getSnapshotJson());
        vo.setConditionExpression(extractConditionExpression(entity.getSnapshotJson()));
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }

    private BusinessRuleHitRecordVO toHitVO(BusinessRuleHitRecord entity) {
        BusinessRuleHitRecordVO vo = new BusinessRuleHitRecordVO();
        vo.setId(entity.getId());
        vo.setRuleCode(entity.getRuleCode());
        vo.setBusinessType(entity.getBusinessType());
        vo.setBusinessId(entity.getBusinessId());
        vo.setThresholdValue(entity.getThresholdValue());
        vo.setActualValue(entity.getActualValue());
        vo.setEffect(entity.getEffect());
        vo.setHitResult(entity.getHitResult());
        vo.setCreatedTime(entity.getCreatedTime());
        return vo;
    }
}
