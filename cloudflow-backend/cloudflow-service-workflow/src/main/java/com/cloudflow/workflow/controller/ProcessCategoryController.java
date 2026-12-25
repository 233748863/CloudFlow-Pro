package com.cloudflow.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.workflow.domain.dto.ProcessCategorySaveDTO;
import com.cloudflow.workflow.domain.vo.ProcessCategoryVO;
import com.cloudflow.workflow.service.IProcessCategoryService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程分类管理控制器（统一管理流程定义与模板分类）。
 */
@RestController
@RequestMapping("/category")
@RequiredArgsConstructor
public class ProcessCategoryController {

    private final IProcessCategoryService processCategoryService;

    @GetMapping("/tree")
    @SaCheckPermission("workflow:category:list")
    public R<List<ProcessCategoryVO>> tree() {
        return R.ok(processCategoryService.listCategoryTree());
    }

    @GetMapping("/list")
    @SaCheckPermission("workflow:category:list")
    public R<List<ProcessCategoryVO>> list() {
        return R.ok(processCategoryService.listAll());
    }

    @GetMapping("/{categoryId}")
    @SaCheckPermission("workflow:category:list")
    public R<ProcessCategoryVO> getInfo(@PathVariable Long categoryId) {
        return R.ok(processCategoryService.getById(categoryId));
    }

    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("workflow:category:manage")
    public R<Void> add(@RequestBody ProcessCategorySaveDTO category) {
        processCategoryService.add(category.toEntity());
        return R.ok();
    }

    @PutMapping
    @SaCheckPermission("workflow:category:manage")
    public R<Void> edit(@RequestBody ProcessCategorySaveDTO category) {
        processCategoryService.update(category.toEntity());
        return R.ok();
    }

    @DeleteMapping("/{categoryId}")
    @SaCheckPermission("workflow:category:manage")
    public R<Void> remove(@PathVariable Long categoryId) {
        processCategoryService.delete(categoryId);
        return R.ok();
    }
}
