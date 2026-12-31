package com.cloudflow.workflow.service.form;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.FormItemDef;
import com.cloudflow.workflow.domain.dto.form.FormDtos.FormCloneReq;
import com.cloudflow.workflow.domain.dto.form.FormDtos.FormQuery;
import com.cloudflow.workflow.domain.dto.form.FormDtos.FormRollbackReq;
import com.cloudflow.workflow.domain.dto.form.FormDtos.FormSaveReq;
import com.cloudflow.workflow.domain.entity.WfForm;
import com.cloudflow.workflow.domain.entity.WfFormVersion;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormDetailVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormFieldDiffVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormItemVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormSummaryStatsVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormVersionDiffVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormVersionVO;
import com.cloudflow.workflow.engine.core.GraphCompiler;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfDefinitionVersionMapper;
import com.cloudflow.workflow.mapper.WfFormMapper;
import com.cloudflow.workflow.mapper.WfFormVersionMapper;
import com.cloudflow.workflow.service.integration.WorkflowAuditService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 低代码表单主档与不可变版本治理服务（支持 SHA-256 变更去重、字段级 Diff 对比、一键回滚与安全删除保护）。
 */
@Service
@RequiredArgsConstructor
public class FormManageService {

    private final WfFormMapper formMapper;
    private final WfFormVersionMapper formVersionMapper;
    private final WfDefinitionVersionMapper definitionVersionMapper;
    private final FormSchemaValidator schemaValidator;
    private final GraphCompiler graphCompiler;
    private final WorkflowAuditService auditService;
    private final ObjectMapper objectMapper;

    public FormSummaryStatsVO summaryStats(Long tenantId) {
        FormSummaryStatsVO stats = formMapper.selectSummaryStats(tenantId);
        return stats != null ? stats : new FormSummaryStatsVO();
    }

    public PageResult<FormItemVO> pageForms(Long tenantId, FormQuery query) {
        FormQuery q = query != null ? query : new FormQuery();
        int pageNum = q.getPageNum() != null ? Math.max(1, q.getPageNum()) : 1;
        int pageSize = q.getPageSize() != null ? Math.min(100, Math.max(1, q.getPageSize())) : 20;
        IPage<FormItemVO> page = formMapper.selectFormPage(new Page<>(pageNum, pageSize), tenantId, q);
        return PageResult.build(page);
    }

    public FormDetailVO getDetail(Long tenantId, String formId, Integer versionNo) {
        WfForm form = requireForm(tenantId, formId);
        WfFormVersion ver = versionNo != null
                ? formVersionMapper.selectByFormAndVersion(tenantId, formId, versionNo)
                : formVersionMapper.selectLatestByFormId(tenantId, formId);
        FormDetailVO vo = new FormDetailVO();
        vo.setMeta(toItemVO(form));
        vo.setSchema(ver != null ? schemaValidator.parse(ver.getSchemaJson()) : new FormSchemaDsl());
        vo.setSchemaDigest(ver != null ? ver.getSchemaDigest() : null);
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public FormDetailVO createForm(Long tenantId, FormSaveReq req) {
        if (req == null || req.getFormName() == null || req.getFormName().isBlank()) {
            throw WorkflowException.validationError("表单名称不能为空");
        }
        String formKey = req.getFormKey() != null && !req.getFormKey().isBlank()
                ? req.getFormKey().trim()
                : "form_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        if (formMapper.selectByTenantAndKey(tenantId, formKey) != null) {
            throw WorkflowException.conflict("表单编码 Key 已存在: " + formKey);
        }

        FormSchemaDsl schema = req.getSchema() != null ? req.getSchema() : new FormSchemaDsl();
        String schemaJson = writeJson(schema);
        String digest = graphCompiler.computeDigest(schemaJson);
        String formId = "frm_" + UUID.randomUUID().toString().replace("-", "");
        LocalDateTime now = LocalDateTime.now();
        String operator = UserContext.getUserName() != null ? UserContext.getUserName() : "admin";

        WfForm form = new WfForm();
        form.setFormId(formId);
        form.setTenantId(tenantId);
        form.setFormKey(formKey);
        form.setFormName(req.getFormName().trim());
        form.setCategoryId(req.getCategoryId());
        form.setDescription(req.getDescription());
        form.setLatestVersionNo(1);
        form.setPublishedVersionNo("DRAFT".equalsIgnoreCase(req.getStatus()) ? null : 1);
        form.setStatus("DRAFT".equalsIgnoreCase(req.getStatus()) ? "DRAFT" : "PUBLISHED");
        form.setDeleted(0);
        form.setCreateBy(operator);
        form.setCreateTime(now);
        form.setUpdateBy(operator);
        form.setUpdateTime(now);
        formMapper.insert(form);

        WfFormVersion ver = new WfFormVersion();
        ver.setFormVersionId("fv_" + UUID.randomUUID().toString().replace("-", ""));
        ver.setTenantId(tenantId);
        ver.setFormId(formId);
        ver.setFormKey(formKey);
        ver.setVersionNo(1);
        ver.setSchemaJson(schemaJson);
        ver.setSchemaDigest(digest);
        ver.setChangeLog(req.getChangeLog() != null ? req.getChangeLog() : "初始创建表单");
        ver.setIsRollback(0);
        ver.setCreateBy(operator);
        ver.setCreateTime(now);
        formVersionMapper.insert(ver);

        auditService.record("FORM_CREATE", "FORM", formId, form.getFormName(), "新建低代码表单", Map.of("formKey", formKey));
        return getDetail(tenantId, formId, 1);
    }

    @Transactional(rollbackFor = Exception.class)
    public FormDetailVO updateForm(Long tenantId, String formId, FormSaveReq req) {
        WfForm form = requireForm(tenantId, formId);
        if (req.getFormName() != null && !req.getFormName().isBlank()) {
            form.setFormName(req.getFormName().trim());
        }
        if (req.getCategoryId() != null) {
            form.setCategoryId(req.getCategoryId());
        }
        if (req.getDescription() != null) {
            form.setDescription(req.getDescription());
        }
        String operator = UserContext.getUserName() != null ? UserContext.getUserName() : "admin";
        form.setUpdateBy(operator);
        form.setUpdateTime(LocalDateTime.now());

        if (req.getSchema() != null) {
            String schemaJson = writeJson(req.getSchema());
            String digest = graphCompiler.computeDigest(schemaJson);
            WfFormVersion latest = formVersionMapper.selectLatestByFormId(tenantId, formId);
            if (latest == null || !Objects.equals(latest.getSchemaDigest(), digest)) {
                int nextNo = (form.getLatestVersionNo() == null ? 0 : form.getLatestVersionNo()) + 1;
                WfFormVersion ver = new WfFormVersion();
                ver.setFormVersionId("fv_" + UUID.randomUUID().toString().replace("-", ""));
                ver.setTenantId(tenantId);
                ver.setFormId(formId);
                ver.setFormKey(form.getFormKey());
                ver.setVersionNo(nextNo);
                ver.setSchemaJson(schemaJson);
                ver.setSchemaDigest(digest);
                ver.setChangeLog(req.getChangeLog() != null ? req.getChangeLog() : "更新表单结构");
                ver.setIsRollback(0);
                ver.setCreateBy(operator);
                ver.setCreateTime(LocalDateTime.now());
                formVersionMapper.insert(ver);
                form.setLatestVersionNo(nextNo);
            }
        }
        if ("PUBLISHED".equalsIgnoreCase(req.getStatus())) {
            form.setStatus("PUBLISHED");
            form.setPublishedVersionNo(form.getLatestVersionNo());
        } else if ("DISABLED".equalsIgnoreCase(req.getStatus())) {
            form.setStatus("DISABLED");
        }
        formMapper.updateById(form);
        return getDetail(tenantId, formId, form.getLatestVersionNo());
    }

    @Transactional(rollbackFor = Exception.class)
    public FormDetailVO cloneForm(Long tenantId, String formId, FormCloneReq req) {
        FormDetailVO src = getDetail(tenantId, formId, null);
        FormSaveReq save = new FormSaveReq();
        save.setFormKey(req != null && req.getFormKey() != null ? req.getFormKey()
                : (src.getMeta().getFormKey() + "_copy_" + System.currentTimeMillis() % 10000));
        save.setFormName(req != null && req.getFormName() != null ? req.getFormName()
                : (src.getMeta().getFormName() + "（副本）"));
        save.setCategoryId(req != null && req.getCategoryId() != null ? req.getCategoryId() : src.getMeta().getCategoryId());
        save.setDescription(src.getMeta().getDescription());
        save.setSchema(src.getSchema());
        save.setStatus("PUBLISHED");
        save.setChangeLog("克隆自表单 " + src.getMeta().getFormName());
        return createForm(tenantId, save);
    }

    @Audit(name = "删除低代码表单", spel = "#formId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteForm(Long tenantId, String formId) {
        WfForm form = requireForm(tenantId, formId);
        long refCount = definitionVersionMapper.countActiveByFormId(tenantId, formId);
        if (refCount > 0L) {
            throw WorkflowException.conflict("该表单正被 " + refCount + " 个启用中的流程引用，无法删除");
        }
        formMapper.deleteById(formId);
        auditService.record("FORM_DELETE", "FORM", formId, form.getFormName(), "删除低代码表单", Map.of("formKey", form.getFormKey()));
    }

    public List<FormVersionVO> listVersions(Long tenantId, String formId) {
        requireForm(tenantId, formId);
        List<WfFormVersion> list = formVersionMapper.selectVersionsByFormId(tenantId, formId);
        List<FormVersionVO> out = new ArrayList<>();
        for (WfFormVersion v : list) {
            FormVersionVO vo = new FormVersionVO();
            vo.setFormVersionId(v.getFormVersionId());
            vo.setFormId(v.getFormId());
            vo.setVersionNo(v.getVersionNo());
            vo.setSchemaDigest(v.getSchemaDigest());
            vo.setChangeLog(v.getChangeLog());
            vo.setIsRollback(v.getIsRollback() != null && v.getIsRollback() == 1);
            vo.setRollbackFromVer(v.getRollbackFromVer());
            vo.setCreateBy(v.getCreateBy());
            vo.setCreateTime(v.getCreateTime());
            out.add(vo);
        }
        return out;
    }

    public FormVersionDiffVO compareVersions(Long tenantId, String formId, int fromVer, int toVer) {
        WfFormVersion v1 = formVersionMapper.selectByFormAndVersion(tenantId, formId, fromVer);
        WfFormVersion v2 = formVersionMapper.selectByFormAndVersion(tenantId, formId, toVer);
        if (v1 == null || v2 == null) {
            throw WorkflowException.notFound("待对比的表单版本不存在");
        }
        Map<String, FormItemDef> map1 = toFieldMap(schemaValidator.parse(v1.getSchemaJson()));
        Map<String, FormItemDef> map2 = toFieldMap(schemaValidator.parse(v2.getSchemaJson()));

        FormVersionDiffVO diff = new FormVersionDiffVO();
        diff.setFromVersionNo(fromVer);
        diff.setToVersionNo(toVer);

        for (Map.Entry<String, FormItemDef> e : map2.entrySet()) {
            if (!map1.containsKey(e.getKey())) {
                FormFieldDiffVO d = new FormFieldDiffVO();
                d.setFieldId(e.getKey());
                d.setLabel(e.getValue().getLabel());
                d.setChangeType("ADDED");
                d.setAfterSummary(describeField(e.getValue()));
                diff.getDiffs().add(d);
            } else {
                String before = describeField(map1.get(e.getKey()));
                String after = describeField(e.getValue());
                if (!before.equals(after)) {
                    FormFieldDiffVO d = new FormFieldDiffVO();
                    d.setFieldId(e.getKey());
                    d.setLabel(e.getValue().getLabel());
                    d.setChangeType("MODIFIED");
                    d.setBeforeSummary(before);
                    d.setAfterSummary(after);
                    diff.getDiffs().add(d);
                }
            }
        }
        for (Map.Entry<String, FormItemDef> e : map1.entrySet()) {
            if (!map2.containsKey(e.getKey())) {
                FormFieldDiffVO d = new FormFieldDiffVO();
                d.setFieldId(e.getKey());
                d.setLabel(e.getValue().getLabel());
                d.setChangeType("REMOVED");
                d.setBeforeSummary(describeField(e.getValue()));
                diff.getDiffs().add(d);
            }
        }
        return diff;
    }

    @Transactional(rollbackFor = Exception.class)
    public FormDetailVO rollbackVersion(Long tenantId, String formId, FormRollbackReq req) {
        WfForm form = requireForm(tenantId, formId);
        WfFormVersion target = formVersionMapper.selectByFormAndVersion(tenantId, formId, req.getTargetVersionNo());
        if (target == null) {
            throw WorkflowException.notFound("回滚目标表单版本不存在: v" + req.getTargetVersionNo());
        }
        int nextNo = (form.getLatestVersionNo() == null ? 0 : form.getLatestVersionNo()) + 1;
        String operator = UserContext.getUserName() != null ? UserContext.getUserName() : "admin";

        WfFormVersion created = new WfFormVersion();
        created.setFormVersionId("fv_" + UUID.randomUUID().toString().replace("-", ""));
        created.setTenantId(tenantId);
        created.setFormId(formId);
        created.setFormKey(form.getFormKey());
        created.setVersionNo(nextNo);
        created.setSchemaJson(target.getSchemaJson());
        created.setSchemaDigest(target.getSchemaDigest());
        created.setChangeLog(req.getChangeLog() != null ? req.getChangeLog() : ("回滚至 v" + target.getVersionNo()));
        created.setIsRollback(1);
        created.setRollbackFromVer(target.getVersionNo());
        created.setCreateBy(operator);
        created.setCreateTime(LocalDateTime.now());
        formVersionMapper.insert(created);

        form.setLatestVersionNo(nextNo);
        form.setPublishedVersionNo(nextNo);
        form.setStatus("PUBLISHED");
        form.setUpdateBy(operator);
        form.setUpdateTime(LocalDateTime.now());
        formMapper.updateById(form);

        auditService.record("FORM_ROLLBACK", "FORM", formId, form.getFormName(),
                "表单回滚至 v" + target.getVersionNo(), Map.of("newVersion", nextNo));
        return getDetail(tenantId, formId, nextNo);
    }

    private WfForm requireForm(Long tenantId, String formId) {
        WfForm form = formMapper.selectByTenantAndId(tenantId, formId);
        if (form == null) {
            throw WorkflowException.notFound("表单不存在: " + formId);
        }
        return form;
    }

    private Map<String, FormItemDef> toFieldMap(FormSchemaDsl dsl) {
        Map<String, FormItemDef> map = new LinkedHashMap<>();
        for (FormItemDef item : schemaValidator.flattenInputItems(dsl)) {
            if (item.getId() != null) {
                map.put(item.getId(), item);
            }
        }
        return map;
    }

    private String describeField(FormItemDef f) {
        return "类型=" + f.getType() + ", 标签=" + f.getLabel()
                + ", 必填=" + Boolean.TRUE.equals(f.getRequired())
                + ", 栅格=" + f.getSpan() + ", 脱敏=" + f.getDefaultMaskRule();
    }

    private FormItemVO toItemVO(WfForm f) {
        FormItemVO vo = new FormItemVO();
        vo.setFormId(f.getFormId());
        vo.setFormKey(f.getFormKey());
        vo.setFormName(f.getFormName());
        vo.setCategoryId(f.getCategoryId());
        vo.setDescription(f.getDescription());
        vo.setLatestVersionNo(f.getLatestVersionNo());
        vo.setPublishedVersionNo(f.getPublishedVersionNo());
        vo.setStatus(f.getStatus());
        vo.setCreateBy(f.getCreateBy());
        vo.setUpdateTime(f.getUpdateTime());
        return vo;
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            throw WorkflowException.validationError("序列化表单 Schema 失败: " + ex.getMessage());
        }
    }
}
