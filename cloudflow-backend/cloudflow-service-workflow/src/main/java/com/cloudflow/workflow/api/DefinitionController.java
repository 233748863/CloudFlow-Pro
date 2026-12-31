package com.cloudflow.workflow.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.CategorySaveReq;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.DefinitionQuery;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.DefinitionSaveReq;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.DefinitionStatusReq;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.HotMigrateAnalyzeReq;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.HotMigrateExecuteReq;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.PackageImportReq;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.RollbackReq;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.CategoryTreeVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.DefinitionItemVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.DefinitionVersionVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.HotMigrateAnalyzeVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.HotMigrationLogVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.PackageExportVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.PackageImportResultVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.VersionDiffVO;
import com.cloudflow.workflow.engine.migration.HotMigrationEngine;
import com.cloudflow.workflow.service.definition.CategoryService;
import com.cloudflow.workflow.service.definition.DefinitionService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程治理（多级分类树、定义台账、版本演进对比回滚、热迁移与导入导出）REST v2 控制器。
 */
@RestController
@RequestMapping("/v2")
@RequiredArgsConstructor
public class DefinitionController {

    private final CategoryService categoryService;
    private final DefinitionService definitionService;
    private final HotMigrationEngine hotMigrationEngine;

    @GetMapping("/categories/tree")
    @SaCheckPermission("workflow:definition:list")
    public R<List<CategoryTreeVO>> categoryTree() {
        return R.ok(categoryService.getTree(UserContext.getTenantId()));
    }

    @PostMapping("/categories")
    @SaCheckPermission("workflow:category:manage")
    @RepeatSubmit
    @SysLog("新增流程分类")
    public R<CategoryTreeVO> createCategory(@RequestBody CategorySaveReq req) {
        return R.ok(categoryService.create(UserContext.getTenantId(), req));
    }

    @PutMapping("/categories/{categoryId}")
    @SaCheckPermission("workflow:category:manage")
    @SysLog("编辑流程分类")
    public R<CategoryTreeVO> updateCategory(@PathVariable("categoryId") Long categoryId,
                                            @RequestBody CategorySaveReq req) {
        return R.ok(categoryService.update(UserContext.getTenantId(), categoryId, req));
    }

    @DeleteMapping("/categories/{categoryId}")
    @SaCheckPermission("workflow:category:manage")
    @SysLog("删除流程分类")
    public R<Void> deleteCategory(@PathVariable("categoryId") Long categoryId) {
        categoryService.delete(UserContext.getTenantId(), categoryId);
        return R.ok();
    }

    @GetMapping("/definitions")
    @SaCheckPermission("workflow:definition:list")
    public R<PageResult<DefinitionItemVO>> pageDefinitions(@ModelAttribute DefinitionQuery query) {
        return R.ok(definitionService.pageDefinitions(UserContext.getTenantId(), query));
    }

    @PostMapping("/definitions")
    @SaCheckPermission("workflow:definition:edit")
    @RepeatSubmit
    @SysLog("新建流程定义")
    public R<DefinitionItemVO> createDefinition(@RequestBody DefinitionSaveReq req) {
        return R.ok(definitionService.createDefinition(UserContext.getTenantId(), req));
    }

    @PutMapping("/definitions/{definitionId}/status")
    @SaCheckPermission("workflow:definition:publish")
    @SysLog("切换流程启停状态")
    public R<Void> updateStatus(@PathVariable("definitionId") String definitionId,
                                @RequestBody DefinitionStatusReq req) {
        definitionService.updateStatus(UserContext.getTenantId(), definitionId, req.getStatus());
        return R.ok();
    }

    @PostMapping("/definitions/{definitionId}/archive")
    @SaCheckPermission("workflow:definition:archive")
    @RepeatSubmit
    @SysLog("归档流程定义")
    public R<Void> archive(@PathVariable("definitionId") String definitionId) {
        definitionService.archive(UserContext.getTenantId(), definitionId);
        return R.ok();
    }

    @PostMapping("/definitions/{definitionId}/restore")
    @SaCheckPermission("workflow:definition:archive")
    @RepeatSubmit
    @SysLog("恢复已归档流程")
    public R<Void> restore(@PathVariable("definitionId") String definitionId) {
        definitionService.restore(UserContext.getTenantId(), definitionId);
        return R.ok();
    }

    @DeleteMapping("/definitions/{definitionId}")
    @SaCheckPermission("workflow:definition:archive")
    @SysLog("删除流程定义")
    public R<Void> delete(@PathVariable("definitionId") String definitionId) {
        definitionService.deleteDefinition(UserContext.getTenantId(), definitionId);
        return R.ok();
    }

    @GetMapping("/definitions/{definitionId}/versions")
    @SaCheckPermission("workflow:definition:list")
    public R<List<DefinitionVersionVO>> listVersions(@PathVariable("definitionId") String definitionId) {
        return R.ok(definitionService.listVersions(UserContext.getTenantId(), definitionId));
    }

    @GetMapping("/definitions/{definitionId}/versions/compare")
    @SaCheckPermission("workflow:definition:list")
    public R<VersionDiffVO> compareVersions(@PathVariable("definitionId") String definitionId,
                                            @RequestParam("fromVersionNo") int fromVersionNo,
                                            @RequestParam("toVersionNo") int toVersionNo) {
        return R.ok(definitionService.compareVersions(UserContext.getTenantId(), definitionId, fromVersionNo, toVersionNo));
    }

    @PostMapping("/definitions/{definitionId}/versions/rollback")
    @SaCheckPermission("workflow:definition:publish")
    @RepeatSubmit
    @SysLog("回滚流程版本")
    public R<DefinitionVersionVO> rollback(@PathVariable("definitionId") String definitionId,
                                           @RequestBody RollbackReq req) {
        return R.ok(definitionService.rollbackVersion(UserContext.getTenantId(), definitionId, req));
    }

    @PostMapping("/definitions/{definitionId}/hot-migrate/analyze")
    @SaCheckPermission("workflow:definition:migrate")
    @RepeatSubmit.Disabled
    public R<HotMigrateAnalyzeVO> analyzeHotMigrate(@PathVariable("definitionId") String definitionId,
                                                    @RequestBody HotMigrateAnalyzeReq req) {
        return R.ok(hotMigrationEngine.analyze(UserContext.getTenantId(), definitionId, req));
    }

    @PostMapping("/definitions/{definitionId}/hot-migrate/execute")
    @SaCheckPermission("workflow:definition:migrate")
    @RepeatSubmit
    @SysLog("执行在途实例热迁移")
    public R<HotMigrationLogVO> executeHotMigrate(@PathVariable("definitionId") String definitionId,
                                                  @RequestBody HotMigrateExecuteReq req) {
        return R.ok(hotMigrationEngine.execute(UserContext.getTenantId(), definitionId, req));
    }

    @GetMapping("/definitions/{definitionId}/hot-migrate/history")
    @SaCheckPermission("workflow:definition:list")
    public R<List<HotMigrationLogVO>> hotMigrateHistory(@PathVariable("definitionId") String definitionId) {
        return R.ok(definitionService.listHotMigrations(UserContext.getTenantId(), definitionId));
    }

    @GetMapping("/definitions/export")
    @SaCheckPermission("workflow:definition:io")
    public R<PackageExportVO> exportPackage(@RequestParam("definitionIds") List<String> definitionIds) {
        return R.ok(definitionService.exportPackage(UserContext.getTenantId(), definitionIds));
    }

    @PostMapping("/definitions/import/validate")
    @SaCheckPermission("workflow:definition:io")
    @RepeatSubmit.Disabled
    public R<PackageImportResultVO> validateImport(@RequestBody PackageImportReq req) {
        return R.ok(definitionService.validateImportPackage(UserContext.getTenantId(), req));
    }

    @PostMapping("/definitions/import/apply")
    @SaCheckPermission("workflow:definition:io")
    @RepeatSubmit
    @SysLog("导入流程升级包")
    public R<PackageImportResultVO> applyImport(@RequestBody PackageImportReq req) {
        return R.ok(definitionService.applyImportPackage(UserContext.getTenantId(), req));
    }
}
