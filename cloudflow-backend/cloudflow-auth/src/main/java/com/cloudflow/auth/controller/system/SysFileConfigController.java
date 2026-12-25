package com.cloudflow.auth.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.SysFileConfig;
import com.cloudflow.auth.domain.dto.SysFileConfigSaveDTO;
import com.cloudflow.auth.domain.vo.SysFileConfigVO;
import com.cloudflow.auth.service.SysFileConfigService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping({"/system/files/configs", "/system/file/config"})
@RequiredArgsConstructor
public class SysFileConfigController {
    private final SysFileConfigService service;

    @GetMapping({"", "/list"})
    @SaCheckPermission("system:file:config:list")
    public R<PageResult<SysFileConfigVO>> list(PageQuery query) {
        PageResult<SysFileConfig> raw = service.page(query);
        List<SysFileConfigVO> items = raw.getItems().stream().map(this::toVO).toList();
        return R.ok(PageResult.of(items, raw.getTotal(), raw.getPageNum(), raw.getPageSize()));
    }

    @GetMapping("/{configId}")
    @SaCheckPermission("system:file:config:list")
    public R<SysFileConfigVO> detail(@PathVariable("configId") Long configId) {
        return R.ok(toVO(service.detail(configId)));
    }

    @PostMapping
    @SysLog(value = "新增文件存储配置", logParams = false)
    @RepeatSubmit
    @SaCheckPermission("system:file:config:add")
    public R<SysFileConfigVO> create(@Valid @RequestBody SysFileConfigSaveDTO request) {
        return R.ok(toVO(service.save(toEntity(request), true)));
    }

    @PutMapping
    @SysLog(value = "修改文件存储配置", logParams = false)
    @RepeatSubmit
    @SaCheckPermission("system:file:config:edit")
    public R<SysFileConfigVO> update(@Valid @RequestBody SysFileConfigSaveDTO request) {
        return R.ok(toVO(service.save(toEntity(request), false)));
    }

    @DeleteMapping("/{configId}")
    @SysLog(value = "删除文件存储配置", logParams = false)
    @RepeatSubmit
    @SaCheckPermission("system:file:config:remove")
    public R<Void> remove(@PathVariable("configId") Long configId) {
        service.remove(configId);
        return R.ok();
    }

    @PostMapping("/{configId}/test")
    @RepeatSubmit
    @SaCheckPermission("system:file:config:edit")
    public R<Void> testConnection(@PathVariable("configId") Long configId) {
        service.storage(service.require(configId)).testConnection();
        return R.ok();
    }

    private SysFileConfig toEntity(SysFileConfigSaveDTO dto) {
        SysFileConfig entity = new SysFileConfig();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private SysFileConfigVO toVO(SysFileConfig entity) {
        if (entity == null) {
            return null;
        }
        SysFileConfigVO vo = new SysFileConfigVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
