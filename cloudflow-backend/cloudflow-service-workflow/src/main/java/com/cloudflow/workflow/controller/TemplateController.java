package com.cloudflow.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.workflow.domain.WfProcessDefinition;
import com.cloudflow.workflow.domain.dto.CreateFromTemplateRequest;
import com.cloudflow.workflow.domain.dto.CreateTemplateRequest;
import com.cloudflow.workflow.domain.dto.TemplateDTO;
import com.cloudflow.workflow.domain.dto.UpdateTemplateRequest;
import com.cloudflow.workflow.domain.vo.ProcessDefinitionVO;
import com.cloudflow.workflow.service.ITemplateService;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程模板控制器（分类统一由 ProcessCategoryController /category/* 提供）。
 */
@Slf4j
@RestController
@RequestMapping("/templates")
public class TemplateController {

    @Autowired
    private ITemplateService templateService;

    @GetMapping
    @SaCheckPermission("workflow:template:list")
    public R<PageResult<TemplateDTO>> listTemplates(
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String tags,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        try {
            List<String> tagList = null;
            if (StringUtils.hasText(tags)) {
                tagList = List.of(tags.split(","));
            }
            PageResult<TemplateDTO> result = templateService.listTemplates(categoryId, tagList, keyword, status, pageNum, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询模板列表失败", e);
            return R.fail("查询模板列表失败");
        }
    }

    @GetMapping("/tags")
    @SaCheckPermission("workflow:template:list")
    public R<List<String>> listRecommendedTags(@RequestParam(defaultValue = "12") int limit) {
        try {
            return R.ok(templateService.listRecommendedTags(limit));
        } catch (Exception e) {
            log.error("查询模板推荐标签失败", e);
            return R.fail("查询模板推荐标签失败");
        }
    }

    @GetMapping("/{id}")
    @SaCheckPermission("workflow:template:view")
    public R<TemplateDTO> getTemplate(@PathVariable String id) {
        try {
            TemplateDTO template = templateService.getTemplateById(id);
            return R.ok(template);
        } catch (Exception e) {
            log.error("获取模板详情失败, templateId={}", id, e);
            return R.fail("获取模板详情失败");
        }
    }

    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("workflow:template:add")
    public R<TemplateDTO> createTemplate(@RequestBody CreateTemplateRequest request) {
        try {
            TemplateDTO template = templateService.createTemplate(request);
            return R.ok(template);
        } catch (Exception e) {
            log.error("创建模板失败, templateName={}", request.getName(), e);
            return R.fail("创建模板失败");
        }
    }

    @PutMapping("/{id}")
    @SaCheckPermission("workflow:template:add")
    public R<TemplateDTO> updateTemplate(
            @PathVariable String id,
            @RequestBody UpdateTemplateRequest request) {
        try {
            TemplateDTO template = templateService.updateTemplate(id, request);
            return R.ok(template);
        } catch (Exception e) {
            log.error("更新模板失败, templateId={}", id, e);
            return R.fail("更新模板失败");
        }
    }

    @DeleteMapping("/{id}")
    @SaCheckPermission("workflow:template:add")
    public R<Void> deleteTemplate(@PathVariable String id) {
        try {
            templateService.deleteTemplate(id);
            return R.ok();
        } catch (Exception e) {
            log.error("删除模板失败, templateId={}", id, e);
            return R.fail("删除模板失败");
        }
    }

    @RepeatSubmit
    @PostMapping("/{id}/create-workflow")
    @SaCheckPermission("workflow:template:view")
    public R<ProcessDefinitionVO> createWorkflowFromTemplate(
            @PathVariable String id,
            @RequestBody CreateFromTemplateRequest request) {
        try {
            WfProcessDefinition workflow = templateService.createWorkflowFromTemplate(id, request);
            return R.ok(ProcessDefinitionVO.from(workflow));
        } catch (Exception e) {
            log.error("从模板创建流程失败, templateId={}", id, e);
            return R.fail("从模板创建流程失败");
        }
    }
}
