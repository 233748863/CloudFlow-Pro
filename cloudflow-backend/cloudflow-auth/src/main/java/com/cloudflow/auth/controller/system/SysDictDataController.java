package com.cloudflow.auth.controller.system;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.SysDictData;
import com.cloudflow.auth.domain.dto.DictChangeResult;
import com.cloudflow.auth.domain.dto.SysDictDataSaveDTO;
import com.cloudflow.auth.domain.vo.DictChangeApprovalDetailVO;
import com.cloudflow.auth.domain.vo.DictChangeApprovalSummaryVO;
import com.cloudflow.auth.domain.vo.SysDictDataVO;
import com.cloudflow.auth.service.ISysDictTypeService;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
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
 * 字典数据管理
 */
@RestController
@RequestMapping("/system/dict/data")
@RequiredArgsConstructor
public class SysDictDataController {

    private final ISysDictTypeService sysDictTypeService;

    @GetMapping("/type/{dictType}")
    @SaCheckLogin
    @SaCheckPermission("system:lookup:read")
    public R<List<DictionaryOption>> dictType(@PathVariable("dictType") String dictType) {
        return R.ok(sysDictTypeService.selectDictDataByType(dictType).stream()
                .filter(item -> "0".equals(item.getStatus()))
                .map(item -> new DictionaryOption(item.getDictType(), item.getDictLabel(), item.getDictValue(),
                        item.getDictSort(), item.getCssClass(), item.getListClass(), item.getIsDefault(), item.getStatus()))
                .toList());
    }

    public record DictionaryOption(String dictType, String dictLabel, String dictValue, Integer dictSort,
            String cssClass, String listClass, String isDefault, String status) { }

    @GetMapping({"", "/list"})
    @SaCheckPermission("system:dict:list")
    public R<List<SysDictDataVO>> list(@RequestParam(required = false) String dictType) {
        return R.ok(sysDictTypeService.selectDictDataListForAdmin(dictType));
    }

    @GetMapping("/{dictCode}")
    @SaCheckPermission("system:dict:query")
    public R<SysDictDataVO> getInfo(@PathVariable("dictCode") Long dictCode) {
        return R.ok(sysDictTypeService.selectDictDataVOById(dictCode));
    }

    @PostMapping
    @RepeatSubmit
    @SaCheckPermission("system:dict:add")
    public R<DictChangeResult> add(@Valid @RequestBody SysDictDataSaveDTO dto) {
        return R.ok(sysDictTypeService.saveDictData(toEntity(dto)));
    }

    @PutMapping
    @RepeatSubmit
    @SaCheckPermission("system:dict:edit")
    public R<DictChangeResult> edit(@Valid @RequestBody SysDictDataSaveDTO dto) {
        return R.ok(sysDictTypeService.updateDictData(toEntity(dto)));
    }

    @DeleteMapping("/{dictCodes}")
    @SaCheckPermission("system:dict:remove")
    public R<DictChangeResult> remove(@PathVariable("dictCodes") Long[] dictCodes) {
        return R.ok(sysDictTypeService.deleteDictDataByIds(dictCodes));
    }

    @GetMapping("/approvals")
    @SaCheckPermission("system:dict:list")
    public R<List<DictChangeApprovalSummaryVO>> approvalList(@RequestParam(required = false) String dictType) {
        return R.ok(sysDictTypeService.listDictChangeApprovals(dictType));
    }

    @GetMapping("/approvals/{approvalId}")
    @SaCheckPermission("system:dict:query")
    public R<DictChangeApprovalDetailVO> approvalDetail(@PathVariable("approvalId") Long approvalId) {
        return R.ok(sysDictTypeService.getDictChangeApprovalDetail(approvalId));
    }

    private SysDictData toEntity(SysDictDataSaveDTO dto) {
        SysDictData entity = new SysDictData();
        entity.setDictCode(dto.getDictCode());
        entity.setDictSort(dto.getDictSort());
        entity.setDictLabel(dto.getDictLabel());
        entity.setDictValue(dto.getDictValue());
        entity.setDictType(dto.getDictType());
        entity.setCssClass(dto.getCssClass());
        entity.setListClass(dto.getListClass());
        entity.setIsDefault(dto.getIsDefault());
        entity.setStatus(dto.getStatus());
        entity.setRiskLevel(dto.getRiskLevel());
        entity.setVersion(dto.getVersion());
        entity.setRemark(dto.getRemark());
        return entity;
    }
}
