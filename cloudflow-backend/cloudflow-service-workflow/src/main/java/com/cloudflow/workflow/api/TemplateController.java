package com.cloudflow.workflow.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.SaveAsTemplateReq;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.TemplateInstallReq;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.TemplateSaveReq;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.DefinitionItemVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.TemplateItemVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.TemplatePreviewVO;
import com.cloudflow.workflow.service.definition.TemplateService;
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

/**
 * 模板市场 REST v2 控制器。
 */
@RestController
@RequestMapping("/v2/templates")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateService templateService;

    @GetMapping
    @SaCheckPermission("workflow:template:list")
    public R<PageResult<TemplateItemVO>> list(
            @RequestParam(value = "categoryId", required = false) Long categoryId,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "source", required = false) String source,
            @RequestParam(value = "sortBy", required = false) String sortBy,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return R.ok(templateService.pageTemplates(
                UserContext.getTenantId(), categoryId, keyword, source, sortBy, pageNum, pageSize));
    }

    @GetMapping("/{templateId}/preview")
    @SaCheckPermission("workflow:template:list")
    public R<TemplatePreviewVO> preview(@PathVariable("templateId") String templateId) {
        return R.ok(templateService.preview(UserContext.getTenantId(), templateId));
    }

    @PostMapping("/{templateId}/install")
    @SaCheckPermission("workflow:template:install")
    @RepeatSubmit
    @SysLog("一键安装流程模板")
    public R<DefinitionItemVO> install(@PathVariable("templateId") String templateId,
                                       @RequestBody(required = false) TemplateInstallReq req) {
        return R.ok(templateService.install(UserContext.getTenantId(), templateId, req));
    }

    @PostMapping("/from-definition/{definitionId}")
    @SaCheckPermission("workflow:template:manage")
    @RepeatSubmit
    @SysLog("从已有流程沉淀模板")
    public R<TemplateItemVO> saveFromDefinition(@PathVariable("definitionId") String definitionId,
                                                @RequestBody(required = false) SaveAsTemplateReq req) {
        return R.ok(templateService.saveFromDefinition(UserContext.getTenantId(), definitionId, req));
    }

    @PostMapping
    @SaCheckPermission("workflow:template:manage")
    @RepeatSubmit
    @SysLog("新增流程模板")
    public R<TemplateItemVO> create(@RequestBody TemplateSaveReq req) {
        return R.ok(templateService.saveTemplate(UserContext.getTenantId(), null, req));
    }

    @PutMapping("/{templateId}")
    @SaCheckPermission("workflow:template:manage")
    @SysLog("编辑流程模板")
    public R<TemplateItemVO> update(@PathVariable("templateId") String templateId,
                                    @RequestBody TemplateSaveReq req) {
        return R.ok(templateService.saveTemplate(UserContext.getTenantId(), templateId, req));
    }

    @DeleteMapping("/{templateId}")
    @SaCheckPermission("workflow:template:manage")
    @SysLog("删除流程模板")
    public R<Void> delete(@PathVariable("templateId") String templateId) {
        templateService.deleteTemplate(UserContext.getTenantId(), templateId);
        return R.ok();
    }
}
