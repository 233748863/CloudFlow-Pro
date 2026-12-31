package com.cloudflow.workflow.service.definition;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeDef;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeRegistry;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl;
import com.cloudflow.workflow.domain.dto.designer.DesignerDtos.DesignerPublishReq;
import com.cloudflow.workflow.domain.dto.designer.DesignerDtos.DesignerSaveReq;
import com.cloudflow.workflow.domain.dto.designer.DesignerDtos.NodeFieldPermissionItem;
import com.cloudflow.workflow.domain.dto.designer.DesignerDtos.SimulateReq;
import com.cloudflow.workflow.domain.dto.designer.DesignerDtos.ValidateGraphReq;
import com.cloudflow.workflow.domain.entity.WfDefinition;
import com.cloudflow.workflow.domain.entity.WfDefinitionVersion;
import com.cloudflow.workflow.domain.entity.WfForm;
import com.cloudflow.workflow.domain.entity.WfFormVersion;
import com.cloudflow.workflow.domain.entity.WfNodeFieldPermission;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.BusinessTypeOptionVO;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.DesignerLoadVO;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.PublishResultVO;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.SimulationResultVO;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.ValidationResultVO;
import com.cloudflow.workflow.engine.core.GraphCompiler;
import com.cloudflow.workflow.engine.core.TopologyValidator;
import com.cloudflow.workflow.engine.simulation.InMemorySimulator;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfDefinitionMapper;
import com.cloudflow.workflow.mapper.WfDefinitionVersionMapper;
import com.cloudflow.workflow.mapper.WfFormMapper;
import com.cloudflow.workflow.mapper.WfFormVersionMapper;
import com.cloudflow.workflow.mapper.WfNodeFieldPermissionMapper;
import com.cloudflow.workflow.service.form.FormSchemaValidator;
import com.cloudflow.workflow.service.integration.WorkflowAuditService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 流程设计器一体化加载、原子保存草稿、拓扑预检、纯内存试跑与发布不可变版本服务。
 */
@Service
@RequiredArgsConstructor
public class DesignerService {

    private final WfDefinitionMapper definitionMapper;
    private final WfDefinitionVersionMapper versionMapper;
    private final WfFormMapper formMapper;
    private final WfFormVersionMapper formVersionMapper;
    private final WfNodeFieldPermissionMapper permissionMapper;
    private final GraphCompiler graphCompiler;
    private final TopologyValidator topologyValidator;
    private final InMemorySimulator inMemorySimulator;
    private final FormSchemaValidator formSchemaValidator;
    private final BusinessTypeRegistry businessTypeRegistry;
    private final WorkflowAuditService auditService;
    private final ObjectMapper objectMapper;

    public DesignerLoadVO load(Long tenantId, String definitionId, Integer versionNo) {
        WfDefinition def = definitionMapper.selectByTenantAndId(tenantId, definitionId);
        if (def == null) {
            throw WorkflowException.notFound("流程定义不存在: " + definitionId);
        }
        WfDefinitionVersion ver;
        if (versionNo != null) {
            ver = versionMapper.selectByDefAndVersionNo(tenantId, definitionId, versionNo);
        } else if (def.getDraftVersionId() != null) {
            ver = versionMapper.selectByTenantAndId(tenantId, def.getDraftVersionId());
        } else {
            ver = versionMapper.selectByTenantAndId(tenantId, def.getActiveVersionId());
        }
        if (ver == null) {
            throw WorkflowException.notFound("流程版本记录缺失");
        }

        DesignerLoadVO vo = new DesignerLoadVO();
        vo.setDefinitionId(def.getDefinitionId());
        vo.setVersionId(ver.getVersionId());
        vo.setVersionNo(ver.getVersionNo());
        vo.setSemanticVersion(ver.getSemanticVersion());
        vo.setProcessKey(def.getProcessKey());
        vo.setProcessName(def.getProcessName());
        vo.setCategoryId(def.getCategoryId());
        vo.setBusinessType(def.getBusinessType());
        vo.setIcon(def.getIcon());
        vo.setDescription(def.getDescription());
        vo.setStatus(def.getStatus());
        vo.setStartPermType(def.getStartPermType());
        vo.setGraph(graphCompiler.compile(ver.getGraphJson()).getDsl());
        vo.setFormId(ver.getFormId());
        vo.setFormVersionNo(ver.getFormVersionNo());

        try {
            if (def.getTagsJson() != null) {
                vo.setTags(objectMapper.readValue(def.getTagsJson(), new TypeReference<List<String>>() {}));
            }
            if (def.getStartPermJson() != null) {
                vo.setStartPermTargets(objectMapper.readValue(def.getStartPermJson(), new TypeReference<List<Long>>() {}));
            }
        } catch (Exception ignored) {
        }

        if (ver.getFormId() != null && !ver.getFormId().isBlank()) {
            WfForm form = formMapper.selectByTenantAndId(tenantId, ver.getFormId());
            if (form != null) {
                vo.setFormName(form.getFormName());
            }
            WfFormVersion fv = ver.getFormVersionNo() != null
                    ? formVersionMapper.selectByFormAndVersion(tenantId, ver.getFormId(), ver.getFormVersionNo())
                    : formVersionMapper.selectLatestByFormId(tenantId, ver.getFormId());
            if (fv != null) {
                vo.setFormSchema(formSchemaValidator.parse(fv.getSchemaJson()));
            }
        } else {
            vo.setFormSchema(new FormSchemaDsl());
        }

        List<WfNodeFieldPermission> perms = permissionMapper.selectByVersionId(tenantId, ver.getVersionId());
        for (WfNodeFieldPermission p : perms) {
            NodeFieldPermissionItem item = new NodeFieldPermissionItem();
            item.setNodeKey(p.getNodeKey());
            item.setFieldId(p.getFieldId());
            item.setVisible(p.getVisibleFlag() == null || p.getVisibleFlag() == 1);
            item.setEditable(p.getEditableFlag() != null && p.getEditableFlag() == 1);
            item.setRequired(p.getRequiredFlag() != null ? p.getRequiredFlag() == 1 : null);
            item.setMaskRule(p.getMaskRule());
            vo.getFieldPermissions().add(item);
        }

        for (BusinessTypeDef biz : businessTypeRegistry.all()) {
            BusinessTypeOptionVO opt = new BusinessTypeOptionVO();
            opt.setCode(biz.getCode());
            opt.setModule(biz.getModule());
            opt.setDisplayName(biz.getDisplayName());
            vo.getBusinessTypes().add(opt);
        }
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public DesignerLoadVO saveDraft(Long tenantId, DesignerSaveReq req) {
        if (req == null || req.getGraph() == null) {
            throw WorkflowException.validationError("流程图 DSL 不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String op = UserContext.getUserName() != null ? UserContext.getUserName() : "admin";
        String graphJson = writeJson(req.getGraph());
        String digest = graphCompiler.computeDigest(graphJson);

        WfDefinition def;
        if (req.getDefinitionId() == null || req.getDefinitionId().isBlank()) {
            String key = req.getProcessKey() != null && !req.getProcessKey().isBlank()
                    ? req.getProcessKey().trim() : ("wf_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
            if (definitionMapper.selectByTenantAndKey(tenantId, key) != null) {
                throw WorkflowException.conflict("流程 Key 已存在: " + key);
            }
            def = new WfDefinition();
            def.setDefinitionId("wfd_" + UUID.randomUUID().toString().replace("-", ""));
            def.setTenantId(tenantId);
            def.setProcessKey(key);
            def.setProcessName(req.getProcessName() != null && !req.getProcessName().isBlank() ? req.getProcessName() : "未命名流程");
            def.setCategoryId(req.getCategoryId());
            def.setBusinessType(req.getBusinessType());
            def.setIcon(req.getIcon() != null ? req.getIcon() : "git-branch");
            def.setDescription(req.getDescription());
            def.setTagsJson(writeJson(req.getTags() != null ? req.getTags() : List.of()));
            def.setStartPermType(req.getStartPermType() != null ? req.getStartPermType() : "ALL");
            def.setStartPermJson(writeJson(req.getStartPermTargets() != null ? req.getStartPermTargets() : List.of()));
            def.setStatus("DRAFT");
            def.setDeleted(0);
            def.setCreateBy(op);
            def.setCreateTime(now);
            def.setUpdateBy(op);
            def.setUpdateTime(now);
            definitionMapper.insert(def);
        } else {
            def = definitionMapper.selectByTenantAndId(tenantId, req.getDefinitionId());
            if (def == null) {
                throw WorkflowException.notFound("流程定义不存在");
            }
            if (req.getProcessName() != null && !req.getProcessName().isBlank()) {
                def.setProcessName(req.getProcessName().trim());
            }
            if (req.getCategoryId() != null) {
                def.setCategoryId(req.getCategoryId());
            }
            def.setBusinessType(req.getBusinessType());
            if (req.getIcon() != null) {
                def.setIcon(req.getIcon());
            }
            if (req.getDescription() != null) {
                def.setDescription(req.getDescription());
            }
            if (req.getTags() != null) {
                def.setTagsJson(writeJson(req.getTags()));
            }
            if (req.getStartPermType() != null) {
                def.setStartPermType(req.getStartPermType());
            }
            if (req.getStartPermTargets() != null) {
                def.setStartPermJson(writeJson(req.getStartPermTargets()));
            }
            def.setUpdateBy(op);
            def.setUpdateTime(now);
        }

        WfDefinitionVersion draft = def.getDraftVersionId() != null
                ? versionMapper.selectByTenantAndId(tenantId, def.getDraftVersionId()) : null;
        if (draft != null && "DRAFT".equals(draft.getStatus())) {
            draft.setFormId(req.getFormId());
            draft.setFormVersionNo(resolveLatestFormVersion(tenantId, req.getFormId()));
            draft.setGraphJson(graphJson);
            draft.setSettingsJson(writeJson(req.getGraph().getSettings()));
            draft.setModelDigest(digest);
            draft.setUpdateTime(now);
            versionMapper.updateById(draft);
        } else {
            int nextNo = versionMapper.selectMaxVersionNo(tenantId, def.getDefinitionId()) + 1;
            draft = new WfDefinitionVersion();
            draft.setVersionId("wfv_" + UUID.randomUUID().toString().replace("-", ""));
            draft.setTenantId(tenantId);
            draft.setDefinitionId(def.getDefinitionId());
            draft.setProcessKey(def.getProcessKey());
            draft.setVersionNo(nextNo);
            draft.setSemanticVersion(nextNo + ".0.0");
            draft.setStatus("DRAFT");
            draft.setFormId(req.getFormId());
            draft.setFormVersionNo(resolveLatestFormVersion(tenantId, req.getFormId()));
            draft.setGraphJson(graphJson);
            draft.setSettingsJson(writeJson(req.getGraph().getSettings()));
            draft.setModelDigest(digest);
            draft.setChangeType("minor");
            draft.setIsRollback(0);
            draft.setCreateBy(op);
            draft.setCreateTime(now);
            draft.setUpdateTime(now);
            versionMapper.insert(draft);
            def.setDraftVersionId(draft.getVersionId());
        }
        definitionMapper.updateById(def);
        replaceFieldPermissions(tenantId, draft.getVersionId(), req.getFieldPermissions());
        return load(tenantId, def.getDefinitionId(), draft.getVersionNo());
    }

    @Transactional(rollbackFor = Exception.class)
    public PublishResultVO publish(Long tenantId, DesignerPublishReq req) {
        String definitionId = req.getDefinitionId();
        if (req.getDraftPayload() != null) {
            DesignerLoadVO saved = saveDraft(tenantId, req.getDraftPayload());
            definitionId = saved.getDefinitionId();
        }
        WfDefinition def = definitionMapper.selectByTenantAndId(tenantId, definitionId);
        if (def == null) {
            throw WorkflowException.notFound("流程定义不存在");
        }
        String targetVerId = def.getDraftVersionId() != null ? def.getDraftVersionId() : def.getActiveVersionId();
        WfDefinitionVersion ver = versionMapper.selectByTenantAndId(tenantId, targetVerId);
        if (ver == null) {
            throw WorkflowException.notFound("未找到待发布草稿版本");
        }
        WorkflowGraphDsl dsl = graphCompiler.compile(ver.getGraphJson()).getDsl();
        ValidationResultVO check = topologyValidator.validate(dsl);
        if (!check.isValid()) {
            String msg = check.getErrors().isEmpty() ? "流程拓扑校验失败" : check.getErrors().get(0).getMessage();
            throw WorkflowException.validationError("发布拦截：" + msg);
        }

        LocalDateTime now = LocalDateTime.now();
        ver.setStatus("PUBLISHED");
        if (req.getSemanticVersion() != null && !req.getSemanticVersion().isBlank()) {
            ver.setSemanticVersion(req.getSemanticVersion().trim());
        }
        if (req.getChangeType() != null) {
            ver.setChangeType(req.getChangeType());
        }
        if (req.getChangeLog() != null) {
            ver.setChangeLog(req.getChangeLog());
        }
        ver.setFormVersionNo(resolveLatestFormVersion(tenantId, ver.getFormId()));
        ver.setPublishedBy(UserContext.getUserId());
        ver.setPublishedByName(UserContext.getUserName());
        ver.setPublishedAt(now);
        ver.setUpdateTime(now);
        versionMapper.updateById(ver);
        versionMapper.deprecatePublishedVersions(tenantId, def.getDefinitionId(), ver.getVersionId());

        def.setActiveVersionId(ver.getVersionId());
        def.setActiveVersionNo(ver.getVersionNo());
        def.setDraftVersionId(null);
        def.setStatus("ACTIVE");
        def.setUpdateBy(UserContext.getUserName());
        def.setUpdateTime(now);
        definitionMapper.updateById(def);

        auditService.record("DEFINITION_PUBLISH", "DEFINITION", def.getDefinitionId(), def.getProcessName(),
                ver.getChangeLog(), Map.of("versionNo", ver.getVersionNo(), "semanticVersion", ver.getSemanticVersion()));

        PublishResultVO res = new PublishResultVO();
        res.setDefinitionId(def.getDefinitionId());
        res.setVersionId(ver.getVersionId());
        res.setVersionNo(ver.getVersionNo());
        res.setSemanticVersion(ver.getSemanticVersion());
        res.setModelDigest(ver.getModelDigest());
        return res;
    }

    public ValidationResultVO validate(ValidateGraphReq req) {
        return topologyValidator.validate(req != null ? req.getGraph() : null);
    }

    public SimulationResultVO simulate(Long tenantId, Long currentUserId, SimulateReq req) {
        if (req == null || req.getGraph() == null) {
            throw WorkflowException.validationError("仿真试跑流程图不能为空");
        }
        Long starter = req.getStartUserId() != null ? req.getStartUserId() : currentUserId;
        return inMemorySimulator.simulate(tenantId, req.getGraph(), starter, req.getFormData(), req.getNodeAssignees());
    }

    private void replaceFieldPermissions(Long tenantId, String versionId, List<NodeFieldPermissionItem> items) {
        permissionMapper.deleteByVersionId(tenantId, versionId);
        if (items == null || items.isEmpty()) {
            return;
        }
        List<WfNodeFieldPermission> rows = new ArrayList<>();
        for (NodeFieldPermissionItem item : items) {
            if (item.getNodeKey() == null || item.getFieldId() == null) {
                continue;
            }
            WfNodeFieldPermission row = new WfNodeFieldPermission();
            row.setTenantId(tenantId);
            row.setDefinitionVersionId(versionId);
            row.setNodeKey(item.getNodeKey());
            row.setFieldId(item.getFieldId());
            row.setVisibleFlag(item.isVisible() ? 1 : 0);
            row.setEditableFlag(item.isEditable() ? 1 : 0);
            row.setRequiredFlag(item.getRequired() != null ? (item.getRequired() ? 1 : 0) : null);
            row.setMaskRule(item.getMaskRule() != null ? item.getMaskRule() : "NONE");
            rows.add(row);
        }
        if (!rows.isEmpty()) {
            permissionMapper.batchInsert(rows);
        }
    }

    private Integer resolveLatestFormVersion(Long tenantId, String formId) {
        if (formId == null || formId.isBlank()) {
            return null;
        }
        WfForm form = formMapper.selectByTenantAndId(tenantId, formId);
        return form != null ? form.getLatestVersionNo() : null;
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
