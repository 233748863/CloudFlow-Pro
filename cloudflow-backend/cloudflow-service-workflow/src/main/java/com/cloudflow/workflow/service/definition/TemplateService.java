package com.cloudflow.workflow.service.definition;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.SaveAsTemplateReq;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.TemplateInstallReq;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.TemplateSaveReq;
import com.cloudflow.workflow.domain.dto.form.FormDtos.FormSaveReq;
import com.cloudflow.workflow.domain.entity.WfCategory;
import com.cloudflow.workflow.domain.entity.WfDefinition;
import com.cloudflow.workflow.domain.entity.WfDefinitionVersion;
import com.cloudflow.workflow.domain.entity.WfFormVersion;
import com.cloudflow.workflow.domain.entity.WfTemplate;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.DefinitionItemVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.TemplateItemVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.TemplatePreviewVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormDetailVO;
import com.cloudflow.workflow.engine.core.GraphCompiler;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfCategoryMapper;
import com.cloudflow.workflow.mapper.WfDefinitionMapper;
import com.cloudflow.workflow.mapper.WfDefinitionVersionMapper;
import com.cloudflow.workflow.mapper.WfFormVersionMapper;
import com.cloudflow.workflow.mapper.WfTemplateMapper;
import com.cloudflow.workflow.service.form.FormManageService;
import com.cloudflow.workflow.service.form.FormSchemaValidator;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 流程模板市场服务（支持流程图+表单双视图结构预览、一键克隆落地与从已有流程沉淀模板）。
 */
@Service
@RequiredArgsConstructor
public class TemplateService {

    private final WfTemplateMapper templateMapper;
    private final WfCategoryMapper categoryMapper;
    private final WfDefinitionMapper definitionMapper;
    private final WfDefinitionVersionMapper versionMapper;
    private final WfFormVersionMapper formVersionMapper;
    private final FormManageService formManageService;
    private final FormSchemaValidator formSchemaValidator;
    private final GraphCompiler graphCompiler;
    private final ObjectMapper objectMapper;

    public PageResult<TemplateItemVO> pageTemplates(Long tenantId, Long categoryId, String keyword,
                                                    String source, String sortBy, int pageNum, int pageSize) {
        IPage<WfTemplate> page = templateMapper.selectTemplatePage(
                new Page<>(Math.max(1, pageNum), Math.min(100, Math.max(1, pageSize))),
                tenantId, categoryId, keyword, source, sortBy);
        Map<Long, String> catNames = new HashMap<>();
        for (WfCategory c : categoryMapper.selectAllByTenant(tenantId)) {
            catNames.put(c.getCategoryId(), c.getCategoryName());
        }
        List<TemplateItemVO> items = new ArrayList<>();
        for (WfTemplate tpl : page.getRecords()) {
            items.add(toItemVO(tpl, catNames.get(tpl.getCategoryId())));
        }
        return PageResult.of(items, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public TemplatePreviewVO preview(Long tenantId, String templateId) {
        WfTemplate tpl = requireTemplate(tenantId, templateId);
        WfCategory cat = tpl.getCategoryId() != null ? categoryMapper.selectById(tpl.getCategoryId()) : null;
        TemplatePreviewVO vo = new TemplatePreviewVO();
        vo.setMeta(toItemVO(tpl, cat != null ? cat.getCategoryName() : null));
        vo.setGraph(graphCompiler.compile(tpl.getGraphJson()).getDsl());
        vo.setFormSchema(tpl.getFormSchemaJson() != null && !tpl.getFormSchemaJson().isBlank()
                ? formSchemaValidator.parse(tpl.getFormSchemaJson()) : new FormSchemaDsl());
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public DefinitionItemVO install(Long tenantId, String templateId, TemplateInstallReq req) {
        WfTemplate tpl = requireTemplate(tenantId, templateId);
        String processName = req != null && req.getProcessName() != null && !req.getProcessName().isBlank()
                ? req.getProcessName().trim() : tpl.getName();
        String processKey = req != null && req.getProcessKey() != null && !req.getProcessKey().isBlank()
                ? req.getProcessKey().trim() : ("tpl_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
        if (definitionMapper.selectByTenantAndKey(tenantId, processKey) != null) {
            throw WorkflowException.conflict("流程编码 Key 已存在: " + processKey);
        }

        String clonedFormId = null;
        Integer clonedFormVer = null;
        boolean shouldCloneForm = req == null || !Boolean.FALSE.equals(req.getCloneForm());
        if (shouldCloneForm && tpl.getFormSchemaJson() != null && !tpl.getFormSchemaJson().isBlank()) {
            FormSaveReq formReq = new FormSaveReq();
            formReq.setFormKey("frm_" + processKey);
            formReq.setFormName(processName + "表单");
            formReq.setCategoryId(req != null && req.getCategoryId() != null ? req.getCategoryId() : tpl.getCategoryId());
            formReq.setStatus("PUBLISHED");
            formReq.setSchema(formSchemaValidator.parse(tpl.getFormSchemaJson()));
            formReq.setChangeLog("从模板「" + tpl.getName() + "」安装生成");
            FormDetailVO createdForm = formManageService.createForm(tenantId, formReq);
            clonedFormId = createdForm.getMeta().getFormId();
            clonedFormVer = 1;
        }

        String defId = "wfd_" + UUID.randomUUID().toString().replace("-", "");
        String verId = "wfv_" + UUID.randomUUID().toString().replace("-", "");
        LocalDateTime now = LocalDateTime.now();
        String op = UserContext.getUserName() != null ? UserContext.getUserName() : "admin";

        WfDefinition def = new WfDefinition();
        def.setDefinitionId(defId);
        def.setTenantId(tenantId);
        def.setProcessKey(processKey);
        def.setProcessName(processName);
        def.setCategoryId(req != null && req.getCategoryId() != null ? req.getCategoryId() : tpl.getCategoryId());
        def.setBusinessType(req != null ? req.getBusinessType() : null);
        def.setIcon(tpl.getIcon());
        def.setDescription(tpl.getDescription());
        def.setTagsJson(tpl.getTagsJson());
        def.setDraftVersionId(verId);
        def.setTemplateId(templateId);
        def.setStartPermType("ALL");
        def.setStatus("DRAFT");
        def.setDeleted(0);
        def.setCreateBy(op);
        def.setCreateTime(now);
        def.setUpdateBy(op);
        def.setUpdateTime(now);
        definitionMapper.insert(def);

        WfDefinitionVersion ver = new WfDefinitionVersion();
        ver.setVersionId(verId);
        ver.setTenantId(tenantId);
        ver.setDefinitionId(defId);
        ver.setProcessKey(processKey);
        ver.setVersionNo(1);
        ver.setSemanticVersion("1.0.0");
        ver.setStatus("DRAFT");
        ver.setFormId(clonedFormId);
        ver.setFormVersionNo(clonedFormVer);
        ver.setGraphJson(tpl.getGraphJson());
        ver.setModelDigest(graphCompiler.computeDigest(tpl.getGraphJson()));
        ver.setChangeType("minor");
        ver.setChangeLog("基于模板「" + tpl.getName() + "」克隆创建");
        ver.setIsRollback(0);
        ver.setCreateBy(op);
        ver.setCreateTime(now);
        ver.setUpdateTime(now);
        versionMapper.insert(ver);

        templateMapper.incrementUsageCount(templateId);

        DefinitionItemVO vo = new DefinitionItemVO();
        vo.setDefinitionId(defId);
        vo.setProcessKey(processKey);
        vo.setProcessName(processName);
        vo.setFormId(clonedFormId);
        vo.setDraftVersionId(verId);
        vo.setStatus("DRAFT");
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public TemplateItemVO saveFromDefinition(Long tenantId, String definitionId, SaveAsTemplateReq req) {
        WfDefinition def = definitionMapper.selectByTenantAndId(tenantId, definitionId);
        if (def == null) {
            throw WorkflowException.notFound("源流程定义不存在");
        }
        String verId = def.getActiveVersionId() != null ? def.getActiveVersionId() : def.getDraftVersionId();
        WfDefinitionVersion ver = versionMapper.selectByTenantAndId(tenantId, verId);
        if (ver == null) {
            throw WorkflowException.notFound("源流程版本不存在");
        }
        String formSchemaJson = null;
        if (ver.getFormId() != null) {
            WfFormVersion fv = formVersionMapper.selectLatestByFormId(tenantId, ver.getFormId());
            if (fv != null) {
                formSchemaJson = fv.getSchemaJson();
            }
        }
        WfTemplate tpl = new WfTemplate();
        tpl.setTemplateId("tpl_" + UUID.randomUUID().toString().replace("-", ""));
        tpl.setTenantId(tenantId);
        tpl.setCategoryId(req != null && req.getCategoryId() != null ? req.getCategoryId() : def.getCategoryId());
        tpl.setName(req != null && req.getName() != null && !req.getName().isBlank() ? req.getName() : def.getProcessName());
        tpl.setDescription(req != null && req.getDescription() != null ? req.getDescription() : def.getDescription());
        tpl.setIcon(req != null && req.getIcon() != null ? req.getIcon() : def.getIcon());
        tpl.setTagsJson(writeJson(req != null && req.getTags() != null ? req.getTags() : List.of()));
        tpl.setGraphJson(ver.getGraphJson());
        tpl.setFormSchemaJson(formSchemaJson);
        tpl.setIsSystem(0);
        tpl.setUsageCount(0);
        tpl.setStatus("ACTIVE");
        tpl.setCreateBy(UserContext.getUserName());
        tpl.setCreateTime(LocalDateTime.now());
        tpl.setUpdateBy(UserContext.getUserName());
        tpl.setUpdateTime(LocalDateTime.now());
        templateMapper.insert(tpl);
        return toItemVO(tpl, null);
    }

    @Transactional(rollbackFor = Exception.class)
    public TemplateItemVO saveTemplate(Long tenantId, String templateId, TemplateSaveReq req) {
        if (req == null || req.getName() == null || req.getName().isBlank()) {
            throw WorkflowException.validationError("模板名称不能为空");
        }
        boolean isNew = templateId == null || templateId.isBlank();
        WfTemplate tpl = isNew ? new WfTemplate() : requireTemplate(tenantId, templateId);
        if (isNew) {
            tpl.setTemplateId("tpl_" + UUID.randomUUID().toString().replace("-", ""));
            tpl.setTenantId(tenantId);
            tpl.setIsSystem(0);
            tpl.setUsageCount(0);
            tpl.setCreateBy(UserContext.getUserName());
            tpl.setCreateTime(LocalDateTime.now());
        }
        tpl.setCategoryId(req.getCategoryId());
        tpl.setName(req.getName().trim());
        tpl.setDescription(req.getDescription());
        tpl.setIcon(req.getIcon() != null ? req.getIcon() : "sparkles");
        tpl.setTagsJson(writeJson(req.getTags() != null ? req.getTags() : List.of()));
        if (req.getGraph() != null) {
            tpl.setGraphJson(writeJson(req.getGraph()));
        } else if (isNew) {
            tpl.setGraphJson(writeJson(new WorkflowGraphDsl()));
        }
        if (req.getFormSchema() != null) {
            tpl.setFormSchemaJson(writeJson(req.getFormSchema()));
        }
        tpl.setStatus(req.getStatus() != null ? req.getStatus() : "ACTIVE");
        tpl.setUpdateBy(UserContext.getUserName());
        tpl.setUpdateTime(LocalDateTime.now());
        if (isNew) {
            templateMapper.insert(tpl);
        } else {
            templateMapper.updateById(tpl);
        }
        return toItemVO(tpl, null);
    }

    @Audit(name = "删除流程模板", spel = "#templateId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteTemplate(Long tenantId, String templateId) {
        WfTemplate tpl = requireTemplate(tenantId, templateId);
        if (tpl.getIsSystem() != null && tpl.getIsSystem() == 1) {
            throw WorkflowException.permissionDenied("官方内置模板不允许删除");
        }
        templateMapper.deleteById(templateId);
    }

    private WfTemplate requireTemplate(Long tenantId, String templateId) {
        WfTemplate tpl = templateMapper.selectAccessibleById(tenantId, templateId);
        if (tpl == null) {
            throw WorkflowException.notFound("模板不存在: " + templateId);
        }
        return tpl;
    }

    private TemplateItemVO toItemVO(WfTemplate t, String catName) {
        TemplateItemVO vo = new TemplateItemVO();
        vo.setTemplateId(t.getTemplateId());
        vo.setCategoryId(t.getCategoryId());
        vo.setCategoryName(catName);
        vo.setName(t.getName());
        vo.setDescription(t.getDescription());
        vo.setIcon(t.getIcon());
        vo.setIsSystem(t.getIsSystem() != null && t.getIsSystem() == 1);
        vo.setUsageCount(t.getUsageCount());
        vo.setStatus(t.getStatus());
        vo.setUpdateTime(t.getUpdateTime());
        try {
            if (t.getTagsJson() != null) {
                vo.setTags(objectMapper.readValue(t.getTagsJson(), new TypeReference<List<String>>() {}));
            }
            if (t.getGraphJson() != null) {
                WorkflowGraphDsl g = objectMapper.readValue(t.getGraphJson(), WorkflowGraphDsl.class);
                vo.setNodeCount(g.getNodes() != null ? g.getNodes().size() : 0);
            }
            if (t.getFormSchemaJson() != null) {
                FormSchemaDsl f = formSchemaValidator.parse(t.getFormSchemaJson());
                vo.setFieldCount(formSchemaValidator.flattenInputItems(f).size());
            }
        } catch (Exception ignored) {
        }
        return vo;
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
