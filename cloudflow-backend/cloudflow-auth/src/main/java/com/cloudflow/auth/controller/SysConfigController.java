package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.SysConfig;
import com.cloudflow.auth.domain.dto.SysConfigSaveDTO;
import com.cloudflow.auth.domain.vo.SysConfigVO;
import com.cloudflow.auth.service.ISysConfigService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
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

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Set;

@RestController
@RequestMapping({"/system/configs", "/system/config"})
@RequiredArgsConstructor
public class SysConfigController {

    private static final Set<String> CLIENT_CONFIG_KEYS = Set.of(
            "sys.page.defaultPageSize",
            "sys.upload.maxFileSize",
            "sys.upload.allowedTypes",
            "sys.visitor.workflowEnabled",
            "sys.hr.employee.defaultCreateMode");

    private final ISysConfigService sysConfigService;

    @GetMapping({"", "/list"})
    @SaCheckPermission("system:config:list")
    public R<PageResult<SysConfigVO>> list(
            @RequestParam(required = false) String configName,
            @RequestParam(required = false) String configKey,
            @RequestParam(required = false) String configType,
            PageQuery pageQuery) {
        return R.ok(sysConfigService.selectConfigPage(configName, configKey, configType, pageQuery));
    }

    @GetMapping("/{configId}")
    @SaCheckPermission("system:config:query")
    public R<SysConfigVO> getInfo(@PathVariable("configId") Long configId) {
        return R.ok(sysConfigService.selectConfigDetailVO(configId));
    }

    @GetMapping("/configKey/{configKey}")
    @SaCheckPermission("system:config:query")
    public R<String> getConfigKey(@PathVariable("configKey") String configKey) {
        return R.ok(sysConfigService.selectConfigByKey(configKey));
    }

    @GetMapping("/client/{configKey}")
    @SaCheckLogin
    @SaCheckPermission("system:lookup:read")
    public R<String> getClientConfig(@PathVariable("configKey") String configKey) {
        if (!CLIENT_CONFIG_KEYS.contains(configKey)) {
            throw new ServiceException("该参数不向客户端公开", 403);
        }
        return R.ok(sysConfigService.selectConfigByKey(configKey));
    }

    @PostMapping
    @RepeatSubmit
    @SaCheckPermission("system:config:add")
    public R<Void> add(@Valid @RequestBody SysConfigSaveDTO dto) {
        SysConfig config = toEntity(dto);
        if (!sysConfigService.checkConfigKeyUnique(config)) {
            return R.fail("新增参数'" + config.getConfigName() + "'失败，参数键名已存在");
        }
        config.setCreateTime(LocalDateTime.now());
        sysConfigService.save(config);
        return R.ok();
    }

    @PutMapping
    @RepeatSubmit
    @SaCheckPermission("system:config:edit")
    public R<Void> edit(@Valid @RequestBody SysConfigSaveDTO dto) {
        SysConfig config = toEntity(dto);
        if (!sysConfigService.checkConfigKeyUnique(config)) {
            return R.fail("修改参数'" + config.getConfigName() + "'失败，参数键名已存在");
        }
        config.setUpdateTime(LocalDateTime.now());
        sysConfigService.updateById(config);
        return R.ok();
    }

    @DeleteMapping("/{configIds}")
    @SaCheckPermission("system:config:remove")
    public R<Void> remove(@PathVariable("configIds") Long[] configIds) {
        for (Long configId : configIds) {
            SysConfig config = sysConfigService.getById(configId);
            if (config != null && "Y".equals(config.getConfigType())) {
                return R.fail("内置参数'" + config.getConfigKey() + "'不允许删除");
            }
        }
        sysConfigService.removeByIds(Arrays.asList(configIds));
        return R.ok();
    }

    private SysConfig toEntity(SysConfigSaveDTO dto) {
        SysConfig config = new SysConfig();
        config.setConfigId(dto.getConfigId());
        config.setConfigName(dto.getConfigName());
        config.setConfigKey(dto.getConfigKey());
        config.setConfigValue(dto.getConfigValue());
        config.setConfigType(dto.getConfigType());
        config.setConfigScope(dto.getConfigScope());
        config.setRemark(dto.getRemark());
        return config;
    }
}
