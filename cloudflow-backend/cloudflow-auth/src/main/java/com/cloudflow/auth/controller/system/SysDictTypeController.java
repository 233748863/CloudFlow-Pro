package com.cloudflow.auth.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.SysDictType;
import com.cloudflow.auth.domain.dto.SysDictTypeSaveDTO;
import com.cloudflow.auth.domain.vo.SysDictTypeVO;
import com.cloudflow.auth.domain.vo.SysDictVersionVO;
import com.cloudflow.auth.service.ISysDictTypeService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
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
 * 字典类型管理
 */
@RestController
@RequestMapping({"/system/dict/types", "/system/dict/type"})
@RequiredArgsConstructor
public class SysDictTypeController {

    private final ISysDictTypeService sysDictTypeService;

    @GetMapping({"", "/list"})
    @SaCheckPermission("system:dict:list")
    public R<PageResult<SysDictTypeVO>> list(
            @RequestParam(required = false) String dictName,
            @RequestParam(required = false) String dictType,
            @RequestParam(required = false) String status,
            PageQuery pageQuery) {
        return R.ok(sysDictTypeService.selectDictTypePage(dictName, dictType, status, pageQuery));
    }

    @GetMapping("/{dictId}")
    @SaCheckPermission("system:dict:query")
    public R<SysDictTypeVO> getInfo(@PathVariable("dictId") Long dictId) {
        return R.ok(sysDictTypeService.selectDictTypeVOById(dictId));
    }

    @PostMapping
    @RepeatSubmit
    @SaCheckPermission("system:dict:add")
    public R<Boolean> add(@Valid @RequestBody SysDictTypeSaveDTO dto) {
        SysDictType dictType = toEntity(dto);
        if (!sysDictTypeService.checkDictTypeUnique(dictType)) {
            return R.fail("字典类型'" + dictType.getDictType() + "'已存在");
        }
        return R.ok(sysDictTypeService.insertDictType(dictType));
    }

    @PutMapping
    @RepeatSubmit
    @SaCheckPermission("system:dict:edit")
    public R<Boolean> edit(@Valid @RequestBody SysDictTypeSaveDTO dto) {
        SysDictType dictType = toEntity(dto);
        if (!sysDictTypeService.checkDictTypeUnique(dictType)) {
            return R.fail("字典类型'" + dictType.getDictType() + "'已存在");
        }
        return R.ok(sysDictTypeService.updateDictType(dictType));
    }

    @DeleteMapping("/{dictIds}")
    @SaCheckPermission("system:dict:remove")
    public R<Void> remove(@PathVariable("dictIds") Long[] dictIds) {
        sysDictTypeService.deleteDictTypeByIds(dictIds);
        return R.ok();
    }

    @GetMapping("/{dictType}/versions")
    @SaCheckPermission("system:dict:list")
    public R<List<SysDictVersionVO>> versionList(@PathVariable("dictType") String dictType) {
        return R.ok(sysDictTypeService.listDictVersionVOs(dictType));
    }

    @PostMapping("/versions/{versionId}/rollback")
    @RepeatSubmit
    @SaCheckPermission("system:dict:edit")
    public R<Void> rollback(@PathVariable("versionId") Long versionId) {
        sysDictTypeService.rollbackDictVersion(versionId);
        return R.ok();
    }

    @GetMapping("/optionselect")
    @SaCheckPermission("system:dict:list")
    public R<List<SysDictTypeVO>> optionselect() {
        return R.ok(sysDictTypeService.selectDictTypeOptionVOList());
    }

    private SysDictType toEntity(SysDictTypeSaveDTO dto) {
        SysDictType entity = new SysDictType();
        entity.setDictId(dto.getDictId());
        entity.setDictName(dto.getDictName());
        entity.setDictType(dto.getDictType());
        entity.setStatus(dto.getStatus());
        entity.setVersion(dto.getVersion());
        entity.setRemark(dto.getRemark());
        return entity;
    }
}
