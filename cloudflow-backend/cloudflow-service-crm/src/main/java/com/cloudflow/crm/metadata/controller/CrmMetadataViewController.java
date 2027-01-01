package com.cloudflow.crm.metadata.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.crm.metadata.dto.CrmCustomFieldDefSaveDTO;
import com.cloudflow.crm.metadata.dto.CrmCustomFieldDefStatusDTO;
import com.cloudflow.crm.metadata.dto.CrmCustomFieldFilterQueryDTO;
import com.cloudflow.crm.metadata.dto.CrmRecordFieldValuesBatchQueryDTO;
import com.cloudflow.crm.metadata.dto.CrmRecordFieldValuesSaveDTO;
import com.cloudflow.crm.metadata.dto.CrmSavedViewSaveDTO;
import com.cloudflow.crm.metadata.service.CrmCustomFieldDefService;
import com.cloudflow.crm.metadata.service.CrmCustomFieldValueService;
import com.cloudflow.crm.metadata.service.CrmSavedViewService;
import com.cloudflow.crm.metadata.service.CrmWorkspaceMetadataService;
import com.cloudflow.crm.metadata.vo.CrmCustomFieldDefVO;
import com.cloudflow.crm.metadata.vo.CrmCustomFieldFilterResultVO;
import com.cloudflow.crm.metadata.vo.CrmRecordFieldMatrixVO;
import com.cloudflow.crm.metadata.vo.CrmRecordFieldValuesVO;
import com.cloudflow.crm.metadata.vo.CrmSavedViewVO;
import com.cloudflow.crm.metadata.vo.CrmWorkspaceMetadataVO;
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
 * CRM 对象自定义字段元数据、强类型索引值与可保存共享多视图控制器（网关前缀 /crm）。
 */
@RestController
@RequestMapping("/metadata")
@SaCheckLogin
@RequiredArgsConstructor
public class CrmMetadataViewController {

    private final CrmWorkspaceMetadataService workspaceMetadataService;
    private final CrmCustomFieldDefService fieldDefService;
    private final CrmCustomFieldValueService fieldValueService;
    private final CrmSavedViewService savedViewService;

    @GetMapping("/{objectType}/workspace")
    @SaCheckPermission(
            value = {
                    "crm:customer:list", "crm:lead:list", "crm:contact:list",
                    "crm:opportunity:list", "crm:ticket:list",
                    "crm:custom-field:manage", "crm:view:manage", "crm:view:share"
            },
            mode = SaMode.OR
    )
    public R<CrmWorkspaceMetadataVO> getWorkspaceMetadata(@PathVariable("objectType") String objectType) {
        return R.ok(workspaceMetadataService.getWorkspaceMetadata(objectType));
    }

    @GetMapping("/{objectType}/fields")
    @SaCheckPermission(
            value = {
                    "crm:customer:list", "crm:lead:list", "crm:contact:list",
                    "crm:opportunity:list", "crm:ticket:list",
                    "crm:custom-field:manage", "crm:view:manage", "crm:view:share"
            },
            mode = SaMode.OR
    )
    public R<List<CrmCustomFieldDefVO>> listFields(@PathVariable("objectType") String objectType,
                                                   @RequestParam(value = "includeDisabled", defaultValue = "false") boolean includeDisabled) {
        return R.ok(fieldDefService.listFields(objectType, includeDisabled));
    }

    @SysLog("新增CRM自定义字段")
    @RepeatSubmit
    @PostMapping("/fields")
    @SaCheckPermission("crm:custom-field:manage")
    public R<CrmCustomFieldDefVO> createField(@RequestBody @Valid CrmCustomFieldDefSaveDTO dto) {
        return R.ok(fieldDefService.createField(dto));
    }

    @SysLog("修改CRM自定义字段")
    @PutMapping("/fields/{fieldId}")
    @SaCheckPermission("crm:custom-field:manage")
    public R<CrmCustomFieldDefVO> updateField(@PathVariable("fieldId") Long fieldId,
                                              @RequestBody @Valid CrmCustomFieldDefSaveDTO dto) {
        return R.ok(fieldDefService.updateField(fieldId, dto));
    }

    @SysLog("变更CRM自定义字段状态")
    @PutMapping("/fields/{fieldId}/status")
    @SaCheckPermission("crm:custom-field:manage")
    public R<CrmCustomFieldDefVO> updateFieldStatus(@PathVariable("fieldId") Long fieldId,
                                                    @RequestBody @Valid CrmCustomFieldDefStatusDTO dto) {
        return R.ok(fieldDefService.updateFieldStatus(fieldId, dto.getStatus()));
    }

    @SysLog("删除CRM自定义字段")
    @DeleteMapping("/fields/{fieldId}")
    @SaCheckPermission("crm:custom-field:manage")
    public R<Void> deleteField(@PathVariable("fieldId") Long fieldId) {
        fieldDefService.deleteField(fieldId);
        return R.ok();
    }

    @GetMapping("/{objectType}/values/{recordId}")
    @SaCheckPermission(
            value = {
                    "crm:customer:list", "crm:lead:list", "crm:contact:list",
                    "crm:opportunity:list", "crm:ticket:list",
                    "crm:custom-field:manage"
            },
            mode = SaMode.OR
    )
    public R<CrmRecordFieldValuesVO> getRecordValues(@PathVariable("objectType") String objectType,
                                                     @PathVariable("recordId") Long recordId) {
        return R.ok(fieldValueService.getRecordValues(objectType, recordId));
    }

    @RepeatSubmit.Disabled
    @PostMapping("/{objectType}/values/batch")
    @SaCheckPermission(
            value = {
                    "crm:customer:list", "crm:lead:list", "crm:contact:list",
                    "crm:opportunity:list", "crm:ticket:list",
                    "crm:custom-field:manage"
            },
            mode = SaMode.OR
    )
    public R<CrmRecordFieldMatrixVO> batchGetRecordValues(@PathVariable("objectType") String objectType,
                                                          @RequestBody @Valid CrmRecordFieldValuesBatchQueryDTO dto) {
        return R.ok(fieldValueService.batchGetRecordValues(objectType, dto.getRecordIds()));
    }

    @SysLog("保存CRM记录自定义字段值")
    @RepeatSubmit
    @PostMapping("/{objectType}/values")
    @SaCheckPermission(
            value = {
                    "crm:customer:edit", "crm:customer:add",
                    "crm:lead:edit", "crm:lead:add",
                    "crm:contact:edit", "crm:contact:add",
                    "crm:opportunity:edit", "crm:opportunity:add",
                    "crm:ticket:edit", "crm:ticket:add",
                    "crm:custom-field:manage"
            },
            mode = SaMode.OR
    )
    public R<CrmRecordFieldValuesVO> saveRecordValues(@PathVariable("objectType") String objectType,
                                                      @RequestBody @Valid CrmRecordFieldValuesSaveDTO dto) {
        return R.ok(fieldValueService.saveRecordValues(objectType, dto));
    }

    @RepeatSubmit.Disabled
    @PostMapping("/{objectType}/filter-records")
    @SaCheckPermission(
            value = {
                    "crm:customer:list", "crm:lead:list", "crm:contact:list",
                    "crm:opportunity:list", "crm:ticket:list",
                    "crm:custom-field:manage", "crm:view:manage", "crm:view:share"
            },
            mode = SaMode.OR
    )
    public R<CrmCustomFieldFilterResultVO> filterRecordIds(@PathVariable("objectType") String objectType,
                                                           @RequestBody @Valid CrmCustomFieldFilterQueryDTO query) {
        return R.ok(fieldValueService.filterRecordIds(objectType, query));
    }

    @GetMapping("/{objectType}/views")
    @SaCheckPermission(
            value = {
                    "crm:customer:list", "crm:lead:list", "crm:contact:list",
                    "crm:opportunity:list", "crm:ticket:list",
                    "crm:view:manage", "crm:view:share"
            },
            mode = SaMode.OR
    )
    public R<List<CrmSavedViewVO>> listViews(@PathVariable("objectType") String objectType) {
        return R.ok(savedViewService.listVisibleViews(objectType));
    }

    @SysLog("新增CRM共享多视图")
    @RepeatSubmit
    @PostMapping("/views")
    @SaCheckPermission(value = {"crm:view:manage", "crm:view:share"}, mode = SaMode.OR)
    public R<CrmSavedViewVO> createView(@RequestBody @Valid CrmSavedViewSaveDTO dto) {
        return R.ok(savedViewService.createView(dto));
    }

    @SysLog("修改CRM共享多视图")
    @PutMapping("/views/{viewId}")
    @SaCheckPermission(value = {"crm:view:manage", "crm:view:share"}, mode = SaMode.OR)
    public R<CrmSavedViewVO> updateView(@PathVariable("viewId") Long viewId,
                                        @RequestBody @Valid CrmSavedViewSaveDTO dto) {
        return R.ok(savedViewService.updateView(viewId, dto));
    }

    @SysLog("设置CRM默认视图")
    @RepeatSubmit
    @PostMapping("/views/{viewId}/default")
    @SaCheckPermission(value = {"crm:view:manage", "crm:view:share"}, mode = SaMode.OR)
    public R<CrmSavedViewVO> setDefaultView(@PathVariable("viewId") Long viewId) {
        return R.ok(savedViewService.setDefaultView(viewId));
    }

    @SysLog("删除CRM共享多视图")
    @DeleteMapping("/views/{viewId}")
    @SaCheckPermission(value = {"crm:view:manage", "crm:view:share"}, mode = SaMode.OR)
    public R<Void> deleteView(@PathVariable("viewId") Long viewId) {
        savedViewService.deleteView(viewId);
        return R.ok();
    }
}
