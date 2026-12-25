package com.cloudflow.workflow.service.impl;

import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.utils.SecurityUtils;
import com.cloudflow.workflow.domain.WfProcessCategory;
import com.cloudflow.workflow.domain.WfProcessDefinition;
import com.cloudflow.workflow.domain.WorkflowTemplate;
import com.cloudflow.workflow.domain.dto.CreateFromTemplateRequest;
import com.cloudflow.workflow.domain.dto.CreateTemplateRequest;
import com.cloudflow.workflow.domain.dto.TemplateDTO;
import com.cloudflow.workflow.domain.dto.UpdateTemplateRequest;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfProcessCategoryMapper;
import com.cloudflow.workflow.mapper.WorkflowTemplateMapper;
import com.cloudflow.workflow.model.WorkflowGraphModelResolver;
import com.cloudflow.workflow.security.WorkflowSecurityUtils;
import com.cloudflow.workflow.service.ITemplateService;
import com.cloudflow.workflow.service.IWfDefinitionService;
import com.cloudflow.workflow.service.WorkflowTriggerSecrets;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 流程模板服务实现类（统一关联 wf_process_category，100% SQL 位于 WorkflowTemplateMapper.xml）。
 */
@Slf4j
@Service
public class TemplateServiceImpl implements ITemplateService {

    @Autowired
    private WorkflowTemplateMapper templateMapper;

    @Autowired
    private WfProcessCategoryMapper categoryMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IWfDefinitionService wfDefinitionService;

    @Autowired
    private WorkflowGraphModelResolver workflowGraphModelResolver;

    @Autowired
    private WorkflowTriggerSecrets triggerSecrets;

    @Override
    public PageResult<TemplateDTO> listTemplates(String categoryId, List<String> tags, String keyword, String status, int pageNum, int pageSize) {
        Long currentTenantId = WorkflowSecurityUtils.getCurrentTenantId();
        boolean isAdmin = SecurityUtils.isAdmin();
        String normalizedStatus = normalizeListStatus(status, isAdmin);
        Long parsedCategoryId = parseCategoryId(categoryId);

        long total = templateMapper.countByFilter(currentTenantId, normalizedStatus, parsedCategoryId, tags, keyword);
        long offset = (long) Math.max(0, pageNum - 1) * pageSize;
        List<WorkflowTemplate> records = total > 0
                ? templateMapper.selectPageByFilter(currentTenantId, normalizedStatus, parsedCategoryId, tags, keyword, offset, pageSize)
                : List.of();
        Map<Long, String> categoryNameMap = loadCategoryNameMap(records);

        List<TemplateDTO> dtoList = records.stream()
                .map(template -> convertToDTO(template, categoryNameMap))
                .toList();
        return PageResult.of(dtoList, total, pageNum, pageSize);
    }

    @Override
    public TemplateDTO getTemplateById(String id) {
        WorkflowTemplate template = templateMapper.selectById(id);
        if (template == null) {
            throw new WorkflowException("模板不存在: " + id);
        }
        assertTemplateReadable(template, "查看模板");
        return convertToDTO(template, loadCategoryNameMap(List.of(template)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TemplateDTO createTemplate(CreateTemplateRequest request) {
        validateCreateRequest(request);
        String definitionJson = convertObjectToJson(request.getDefinition());
        if (!validateTemplateStructure(definitionJson)) {
            throw new WorkflowException("模板结构无效");
        }
        Long categoryId = requireValidCategoryId(request.getCategoryId());

        WorkflowTemplate template = new WorkflowTemplate();
        template.setId(UUID.randomUUID().toString().replace("-", ""));
        template.setName(request.getName());
        template.setDescription(request.getDescription());
        template.setCategoryId(categoryId);
        template.setTags(convertTagsToJson(request.getTags()));
        template.setDefinition(triggerSecrets.protectModel(definitionJson, null));
        template.setPreviewImage(request.getPreviewImage());
        Long userId = WorkflowSecurityUtils.getCurrentUserId();
        template.setCreatedBy(userId != null ? userId.toString() : null);
        template.setCreatedAt(LocalDateTime.now());
        template.setUpdatedAt(LocalDateTime.now());
        template.setUsageCount(0);
        template.setIsSystem(0);
        template.setStatus(resolveTemplateStatus(request.getStatus(), "active"));
        template.setTenantId(WorkflowSecurityUtils.getCurrentTenantId());

        templateMapper.insert(template);
        return convertToDTO(template, loadCategoryNameMap(List.of(template)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新模板")
    public TemplateDTO updateTemplate(String id, UpdateTemplateRequest request) {
        WorkflowTemplate template = templateMapper.selectById(id);
        if (template == null) {
            throw new WorkflowException("模板不存在: " + id);
        }
        assertTemplateWritable(template, "更新模板");

        if (request.getDefinition() != null) {
            String definitionJson = convertObjectToJson(request.getDefinition());
            if (!validateTemplateStructure(definitionJson)) {
                throw new WorkflowException("模板结构无效");
            }
            template.setDefinition(triggerSecrets.protectModel(definitionJson, template.getDefinition()));
        }
        if (StringUtils.hasText(request.getName())) {
            template.setName(request.getName());
        }
        if (StringUtils.hasText(request.getDescription())) {
            template.setDescription(request.getDescription());
        }
        if (StringUtils.hasText(request.getCategoryId())) {
            template.setCategoryId(requireValidCategoryId(request.getCategoryId()));
        }
        if (request.getTags() != null) {
            template.setTags(convertTagsToJson(request.getTags()));
        }
        if (StringUtils.hasText(request.getPreviewImage())) {
            template.setPreviewImage(request.getPreviewImage());
        }
        if (StringUtils.hasText(request.getStatus())) {
            template.setStatus(resolveTemplateStatus(request.getStatus(), template.getStatus()));
        }
        template.setUpdatedAt(LocalDateTime.now());
        templateMapper.updateById(template);
        return convertToDTO(template, loadCategoryNameMap(List.of(template)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "删除模板", diff = true, highRisk = true)
    public void deleteTemplate(String id) {
        WorkflowTemplate template = templateMapper.selectById(id);
        if (template == null) {
            throw new WorkflowException("模板不存在: " + id);
        }
        assertTemplateWritable(template, "删除模板");
        int usageCount = checkTemplateUsage(id);
        if (usageCount > 0) {
            throw new WorkflowException("该模板正在被 " + usageCount + " 个流程使用，无法删除");
        }
        templateMapper.deleteById(id);
    }

    @Override
    public boolean validateTemplateStructure(String definition) {
        try {
            return workflowGraphModelResolver.validateGraphModel(definition);
        } catch (Exception e) {
            log.error("验证模板结构失败", e);
            return false;
        }
    }

    @Override
    public int checkTemplateUsage(String templateId) {
        return templateMapper.countWorkflowsByTemplateId(templateId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementUsageCount(String templateId) {
        WorkflowTemplate template = templateMapper.selectById(templateId);
        if (template != null) {
            assertTemplateReadable(template, "更新模板使用次数");
        }
        templateMapper.incrementUsageCount(templateId);
    }

    @Override
    public List<String> listRecommendedTags(int limit) {
        int normalizedLimit = Math.max(1, Math.min(limit, 50));
        Long currentTenantId = WorkflowSecurityUtils.getCurrentTenantId();
        Map<String, Integer> tagCounter = new HashMap<>();
        List<WorkflowTemplate> templates = templateMapper.selectActiveTagsSource(currentTenantId);
        for (WorkflowTemplate template : templates) {
            for (String tag : convertJsonToTags(template.getTags())) {
                if (!StringUtils.hasText(tag)) {
                    continue;
                }
                tagCounter.merge(tag.trim(), 1, Integer::sum);
            }
        }
        return tagCounter.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue)
                        .reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(normalizedLimit)
                .map(Map.Entry::getKey)
                .toList();
    }

    private void validateCreateRequest(CreateTemplateRequest request) {
        if (!StringUtils.hasText(request.getName())) {
            throw new WorkflowException("模板名称不能为空");
        }
        if (!StringUtils.hasText(request.getDescription())) {
            throw new WorkflowException("模板描述不能为空");
        }
        if (!StringUtils.hasText(request.getCategoryId())) {
            throw new WorkflowException("模板分类不能为空");
        }
        if (request.getTags() == null || request.getTags().isEmpty()) {
            throw new WorkflowException("模板标签不能为空");
        }
        if (request.getDefinition() == null) {
            throw new WorkflowException("流程定义不能为空");
        }
    }

    private Long parseCategoryId(String categoryId) {
        if (!StringUtils.hasText(categoryId)) {
            return null;
        }
        try {
            return Long.valueOf(categoryId.trim());
        } catch (NumberFormatException ex) {
            throw WorkflowException.validationError("无效的模板分类ID: " + categoryId);
        }
    }

    private Long requireValidCategoryId(String categoryId) {
        Long id = parseCategoryId(categoryId);
        if (id == null) {
            throw WorkflowException.validationError("模板分类不能为空");
        }
        return id;
    }

    private String convertObjectToJson(Object obj) {
        try {
            if (obj instanceof String text) {
                return text;
            }
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new WorkflowException("流程定义格式错误");
        }
    }

    private Object convertJsonToObject(String json) {
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            return null;
        }
    }

    private String convertTagsToJson(List<String> tags) {
        try {
            return objectMapper.writeValueAsString(tags);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> convertJsonToTags(String tagsJson) {
        if (!StringUtils.hasText(tagsJson)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(tagsJson, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private TemplateDTO convertToDTO(WorkflowTemplate template, Map<Long, String> categoryNameMap) {
        TemplateDTO dto = new TemplateDTO();
        BeanUtils.copyProperties(template, dto);
        if (template.getCategoryId() != null) {
            dto.setCategoryId(String.valueOf(template.getCategoryId()));
            dto.setCategoryName(categoryNameMap.get(template.getCategoryId()));
        }
        if (StringUtils.hasText(template.getTags())) {
            dto.setTags(convertJsonToTags(template.getTags()));
        }
        if (StringUtils.hasText(template.getDefinition())) {
            dto.setDefinition(convertJsonToObject(triggerSecrets.maskModel(template.getDefinition())));
        }
        dto.setIsSystem(Integer.valueOf(1).equals(template.getIsSystem()));
        return dto;
    }

    private Map<Long, String> loadCategoryNameMap(List<WorkflowTemplate> templates) {
        List<Long> categoryIds = templates.stream()
                .map(WorkflowTemplate::getCategoryId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (categoryIds.isEmpty()) {
            return Map.of();
        }
        return categoryMapper.selectBatchIds(categoryIds).stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(WfProcessCategory::getCategoryId, WfProcessCategory::getCategoryName, (l, r) -> l));
    }

    private String normalizeListStatus(String rawStatus, boolean isAdmin) {
        if (!isAdmin) {
            return "active";
        }
        if (!StringUtils.hasText(rawStatus)) {
            return "active";
        }
        String normalized = rawStatus.trim().toLowerCase(Locale.ROOT);
        if ("all".equals(normalized) || "active".equals(normalized) || "inactive".equals(normalized)) {
            return normalized;
        }
        throw new WorkflowException("模板状态筛选仅支持 active、inactive 或 all");
    }

    private String resolveTemplateStatus(String rawStatus, String defaultStatus) {
        if (!StringUtils.hasText(rawStatus)) {
            return defaultStatus;
        }
        String normalized = rawStatus.trim().toLowerCase(Locale.ROOT);
        if ("active".equals(normalized) || "inactive".equals(normalized)) {
            return normalized;
        }
        throw new WorkflowException("模板状态仅支持 active 或 inactive");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WfProcessDefinition createWorkflowFromTemplate(String templateId, CreateFromTemplateRequest request) {
        if (!StringUtils.hasText(request.getWorkflowName())) {
            throw new WorkflowException("流程名称不能为空");
        }
        WorkflowTemplate template = templateMapper.selectById(templateId);
        if (template == null) {
            throw new WorkflowException("模板不存在: " + templateId);
        }
        assertTemplateReadable(template, "从模板创建流程");
        if (!"active".equals(template.getStatus())) {
            throw new WorkflowException("模板状态不可用");
        }
        if (!validateTemplateStructure(template.getDefinition())) {
            throw new WorkflowException("模板定义结构无效");
        }

        WfProcessDefinition definition = new WfProcessDefinition();
        definition.setProcessName(request.getWorkflowName());
        definition.setDescription(request.getDescription());
        definition.setCategoryId(template.getCategoryId());
        if (StringUtils.hasText(request.getProcessKey())) {
            definition.setProcessKey(request.getProcessKey());
        } else {
            definition.setProcessKey("wf_" + UUID.randomUUID().toString().substring(0, 8));
        }
        definition.setModelJson(template.getDefinition());
        definition.setVersion(1);
        definition.setIsLatest(1);
        definition.setStatus("DRAFT");
        definition.setTenantId(WorkflowSecurityUtils.getCurrentTenantId());
        definition.setCreateTime(LocalDateTime.now());
        Long userId = WorkflowSecurityUtils.getCurrentUserId();
        definition.setCreateBy(userId != null ? userId.toString() : null);
        definition.setTemplateId(templateId);

        wfDefinitionService.saveProcessDefinition(definition);
        incrementUsageCount(templateId);
        definition.setModelJson(triggerSecrets.maskModel(definition.getModelJson()));
        return definition;
    }

    private void assertTemplateReadable(WorkflowTemplate template, String operation) {
        Long currentTenantId = WorkflowSecurityUtils.getCurrentTenantId();
        if (currentTenantId == null) {
            return;
        }
        Long templateTenantId = template.getTenantId();
        if (templateTenantId == null) {
            if (!Integer.valueOf(1).equals(template.getIsSystem())) {
                throw WorkflowException.permissionDenied(operation);
            }
            return;
        }
        if (!Objects.equals(currentTenantId, templateTenantId)) {
            throw WorkflowException.permissionDenied(operation);
        }
    }

    private void assertTemplateWritable(WorkflowTemplate template, String operation) {
        Long currentTenantId = WorkflowSecurityUtils.getCurrentTenantId();
        if (currentTenantId == null) {
            return;
        }
        if (!Objects.equals(currentTenantId, template.getTenantId())) {
            throw WorkflowException.permissionDenied(operation);
        }
        if (Integer.valueOf(1).equals(template.getIsSystem())) {
            throw WorkflowException.permissionDenied(operation);
        }
    }
}
