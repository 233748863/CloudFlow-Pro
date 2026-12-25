package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.web.MapConverters;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.KnowledgeDocVersion;
import com.cloudflow.oa.domain.KnowledgeDocument;
import com.cloudflow.oa.domain.OaKnowledgeTemplate;
import com.cloudflow.oa.domain.dto.KnowledgeDocumentRequest;
import com.cloudflow.oa.domain.dto.KnowledgeExternalRequests;
import com.cloudflow.oa.domain.dto.KnowledgeTemplateRequest;
import com.cloudflow.oa.domain.vo.KnowledgeDocumentVO;
import com.cloudflow.oa.domain.vo.KnowledgeTemplateVO;
import com.cloudflow.oa.domain.vo.ReadStatsVO;
import com.cloudflow.oa.domain.vo.knowledge.KnowledgeExternalStateVO;
import com.cloudflow.oa.domain.vo.knowledge.KnowledgeVersionDiffVO;
import com.cloudflow.oa.domain.vo.knowledge.KnowledgeVersionVO;
import com.cloudflow.oa.service.IKnowledgeService;
import com.cloudflow.oa.service.IKnowledgeVersionService;
import com.cloudflow.oa.service.IOaKnowledgeTemplateService;
import com.cloudflow.oa.service.impl.KnowledgeExternalService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 知识库文档、对外发布、版本管理与文档模板统一控制器
 */
@RestController
@RequestMapping("/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final IKnowledgeService knowledgeService;
    private final KnowledgeExternalService knowledgeExternalService;
    private final IKnowledgeVersionService knowledgeVersionService;
    private final IOaKnowledgeTemplateService oaKnowledgeTemplateService;
    private final ObjectMapper objectMapper;

    // ==================== 知识库文档 ====================

    @GetMapping("/my-list")
    @SaCheckPermission("oa:knowledge:list")
    public R<List<KnowledgeDocumentVO>> getMyList(@RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String category,
                                                  @RequestParam(required = false) Boolean unreadOnly) {
        List<KnowledgeDocument> list = knowledgeService.getMyReadableList(keyword, category, unreadOnly);
        return R.ok(list.stream().map(KnowledgeDocumentVO::from).toList());
    }

    @GetMapping("/my-submissions")
    @SaCheckPermission("oa:knowledge:list")
    public R<Page<KnowledgeDocumentVO>> getMySubmissions(@RequestParam(required = false) String keyword,
                                                         @RequestParam(required = false) String category,
                                                         @RequestParam(required = false) String status,
                                                         @RequestParam(defaultValue = "1") Integer pageNum,
                                                         @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<KnowledgeDocument> page = knowledgeService.getMySubmissions(keyword, category, status, pageNum, pageSize);
        return R.ok(toDocumentVOPage(page));
    }

    @GetMapping("/manage-list")
    @SaCheckPermission("oa:knowledge:manage")
    public R<Page<KnowledgeDocumentVO>> getManageList(@RequestParam(required = false) String keyword,
                                                      @RequestParam(required = false) String category,
                                                      @RequestParam(required = false) String status,
                                                      @RequestParam(defaultValue = "1") Integer pageNum,
                                                      @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<KnowledgeDocument> page = knowledgeService.getManageList(keyword, category, status, pageNum, pageSize);
        return R.ok(toDocumentVOPage(page));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("oa:knowledge:list")
    public R<KnowledgeDocumentVO> getInfo(@PathVariable("id") Long id) {
        try {
            return R.ok(KnowledgeDocumentVO.from(knowledgeService.getReadableDetail(id)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("新增知识库文档")
    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("oa:knowledge:add")
    public R<Void> add(@RequestBody KnowledgeDocumentRequest request) {
        try {
            return knowledgeService.createDraft(request.toEntity()) ? R.ok() : R.fail("创建失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改知识库文档")
    @PutMapping
    @SaCheckPermission("oa:knowledge:edit")
    public R<Void> edit(@RequestBody KnowledgeDocumentRequest request) {
        try {
            return knowledgeService.updateDraft(request.toEntity()) ? R.ok() : R.fail("更新失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除知识库文档")
    @DeleteMapping("/{id}")
    @SaCheckPermission("oa:knowledge:remove")
    public R<Void> remove(@PathVariable("id") Long id) {
        try {
            return knowledgeService.removeDocument(id) ? R.ok() : R.fail("删除失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("提交知识库发布审批")
    @RepeatSubmit
    @PostMapping("/submit/{id}")
    @SaCheckPermission("oa:knowledge:submit")
    public R<Void> submit(@PathVariable("id") Long id) {
        try {
            return knowledgeService.submit(id) ? R.ok() : R.fail("提交失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("撤回知识库发布审批")
    @RepeatSubmit
    @PostMapping("/recall/{id}")
    @SaCheckPermission("oa:knowledge:recall")
    public R<Void> recall(@PathVariable("id") Long id) {
        try {
            return knowledgeService.recall(id) ? R.ok() : R.fail("撤回失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @RepeatSubmit.Disabled
    @PostMapping("/read/{id}")
    @SaCheckPermission("oa:knowledge:list")
    public R<Boolean> read(@PathVariable("id") Long id) {
        try {
            return R.ok(knowledgeService.read(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/read-stats/{id}")
    @SaCheckPermission("oa:knowledge:manage")
    public R<ReadStatsVO> getReadStats(@PathVariable("id") Long id) {
        try {
            return R.ok(knowledgeService.getReadStats(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 对外发布 ====================

    @GetMapping("/{id}/external-preview")
    @SaCheckPermission("oa:knowledge:external-publish")
    public R<KnowledgeExternalStateVO> previewExternal(@PathVariable("id") Long id,
                                                       @RequestParam(required = false) Long versionId) {
        return R.ok(knowledgeExternalService.preview(id, versionId));
    }

    @PostMapping("/{id}/external-publish")
    @SaCheckPermission("oa:knowledge:external-publish")
    @RepeatSubmit.Disabled
    @SysLog("对外发布知识版本")
    public R<KnowledgeExternalStateVO> publishExternal(@PathVariable("id") Long id,
                                                       @Valid @RequestBody KnowledgeExternalRequests.Publish request) {
        return R.ok(knowledgeExternalService.publish(id, request));
    }

    @PostMapping("/{id}/external-withdraw")
    @SaCheckPermission("oa:knowledge:external-publish")
    @RepeatSubmit.Disabled
    @SysLog("撤回对外知识版本")
    public R<KnowledgeExternalStateVO> withdrawExternal(@PathVariable("id") Long id,
                                                        @Valid @RequestBody KnowledgeExternalRequests.Version request) {
        return R.ok(knowledgeExternalService.withdraw(id, request));
    }

    // ==================== 版本管理 ====================

    @GetMapping("/{id}/versions")
    @SaCheckPermission("oa:knowledge:list")
    public R<List<KnowledgeVersionVO>> listVersions(@PathVariable("id") Long documentId) {
        return R.ok(MapConverters.toVOList(knowledgeVersionService.listVersions(documentId),
                KnowledgeVersionVO.class, objectMapper));
    }

    @GetMapping("/{id}/versions/{versionNo}")
    @SaCheckPermission("oa:knowledge:list")
    public R<KnowledgeVersionVO> getVersion(@PathVariable("id") Long documentId,
                                            @PathVariable("versionNo") Integer versionNo) {
        KnowledgeDocVersion version = knowledgeVersionService.getVersion(documentId, versionNo);
        if (version == null) {
            return R.fail("指定版本不存在");
        }
        return R.ok(objectMapper.convertValue(version, KnowledgeVersionVO.class));
    }

    @GetMapping("/{id}/versions/diff")
    @SaCheckPermission("oa:knowledge:list")
    public R<KnowledgeVersionDiffVO> diffVersions(@PathVariable("id") Long documentId,
                                                  @RequestParam("from") Integer fromVersion,
                                                  @RequestParam("to") Integer toVersion) {
        try {
            return R.ok(knowledgeVersionService.diff(documentId, fromVersion, toVersion));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("回滚知识库文档到历史版本")
    @RepeatSubmit
    @PostMapping("/{id}/versions/{versionNo}/rollback")
    @SaCheckPermission("oa:knowledge:edit")
    public R<Void> rollbackVersion(@PathVariable("id") Long documentId,
                                   @PathVariable("versionNo") Integer versionNo) {
        try {
            return knowledgeVersionService.rollback(documentId, versionNo) ? R.ok() : R.fail("回滚失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 知识库文档模板 ====================

    @GetMapping("/template/page")
    @SaCheckPermission("oa:knowledge:list")
    public R<Page<KnowledgeTemplateVO>> pageTemplates(@RequestParam(required = false) String keyword,
                                                      @RequestParam(required = false) String category,
                                                      @RequestParam(required = false) String status,
                                                      @RequestParam(defaultValue = "1") Integer pageNum,
                                                      @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<OaKnowledgeTemplate> page = oaKnowledgeTemplateService.page(keyword, category, status, pageNum, pageSize);
        return R.ok(toTemplateVOPage(page));
    }

    @GetMapping("/template/active")
    @SaCheckPermission("oa:knowledge:list")
    public R<List<KnowledgeTemplateVO>> listActiveTemplates(@RequestParam(required = false) String category) {
        List<OaKnowledgeTemplate> list = oaKnowledgeTemplateService.listActive(category);
        return R.ok(list.stream().map(KnowledgeTemplateVO::from).toList());
    }

    @GetMapping("/template/{id}")
    @SaCheckPermission("oa:knowledge:list")
    public R<KnowledgeTemplateVO> getTemplateDetail(@PathVariable("id") Long id) {
        return R.ok(KnowledgeTemplateVO.from(oaKnowledgeTemplateService.getById(id)));
    }

    @SysLog("新增知识库模板")
    @RepeatSubmit
    @PostMapping("/template")
    @SaCheckPermission("oa:knowledge:add")
    public R<Void> addTemplate(@RequestBody KnowledgeTemplateRequest request) {
        try {
            return oaKnowledgeTemplateService.save(request.toEntity()) ? R.ok() : R.fail("新增失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改知识库模板")
    @PutMapping("/template")
    @SaCheckPermission("oa:knowledge:edit")
    public R<Void> editTemplate(@RequestBody KnowledgeTemplateRequest request) {
        return oaKnowledgeTemplateService.update(request.toEntity()) ? R.ok() : R.fail("更新失败");
    }

    @SysLog("删除知识库模板")
    @DeleteMapping("/template/{id}")
    @SaCheckPermission("oa:knowledge:remove")
    public R<Void> removeTemplate(@PathVariable("id") Long id) {
        return oaKnowledgeTemplateService.remove(id) ? R.ok() : R.fail("删除失败");
    }

    @SysLog("使用知识库模板(累加使用次数)")
    @RepeatSubmit
    @PostMapping("/template/{id}/use")
    @SaCheckPermission("oa:knowledge:add")
    public R<String> useTemplate(@PathVariable("id") Long id) {
        return R.ok(oaKnowledgeTemplateService.useTemplate(id));
    }

    private Page<KnowledgeDocumentVO> toDocumentVOPage(Page<KnowledgeDocument> source) {
        Page<KnowledgeDocumentVO> target = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        target.setRecords(source.getRecords().stream().map(KnowledgeDocumentVO::from).toList());
        return target;
    }

    private Page<KnowledgeTemplateVO> toTemplateVOPage(Page<OaKnowledgeTemplate> source) {
        Page<KnowledgeTemplateVO> target = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        target.setRecords(source.getRecords().stream().map(KnowledgeTemplateVO::from).toList());
        return target;
    }
}
