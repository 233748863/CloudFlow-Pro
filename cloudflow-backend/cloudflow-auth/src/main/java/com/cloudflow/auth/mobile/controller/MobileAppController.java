package com.cloudflow.auth.mobile.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import com.cloudflow.auth.mobile.dto.MobileAppReleaseSaveDTO;
import com.cloudflow.auth.mobile.dto.MobileDeviceRegisterDTO;
import com.cloudflow.auth.mobile.service.MobileAppService;
import com.cloudflow.auth.mobile.vo.MobileAppReleaseVO;
import com.cloudflow.auth.mobile.vo.MobileDeviceVO;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 独立移动 App 设备令牌与版本更新控制器（V2-MOB-06）。
 */
@RestController
@RequestMapping("/mobile")
@RequiredArgsConstructor
public class MobileAppController {

    private final MobileAppService mobileAppService;

    @PostMapping("/devices/register")
    @SaCheckPermission("system:auth:info")
    @RepeatSubmit
    @SysLog("登记移动App推送设备")
    public R<MobileDeviceVO> registerDevice(@Valid @RequestBody MobileDeviceRegisterDTO dto) {
        return R.ok(mobileAppService.registerDevice(dto));
    }

    @DeleteMapping("/devices/{deviceId}")
    @SaCheckPermission("system:auth:info")
    @SysLog("解绑移动App推送设备")
    public R<Void> unregisterDevice(@PathVariable String deviceId) {
        mobileAppService.unregisterDevice(deviceId);
        return R.ok();
    }

    @GetMapping("/devices/mine")
    @SaCheckPermission("system:auth:info")
    public R<List<MobileDeviceVO>> listMyDevices() {
        return R.ok(mobileAppService.listMyDevices());
    }

    /**
     * 公开匿名受限接口（网关白名单放行）：独立 App 启动时检查最新版本。
     */
    @GetMapping("/release/latest")
    @SaIgnore
    public R<MobileAppReleaseVO> getLatestRelease(
            @RequestParam String platform,
            @RequestParam(required = false) Long tenantId) {
        Long resolvedTenantId = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(mobileAppService.getLatestRelease(platform, resolvedTenantId));
    }

    @GetMapping("/releases")
    @SaCheckPermission("system:config:list")
    public R<List<MobileAppReleaseVO>> listReleases(@RequestParam(required = false) String platform) {
        return R.ok(mobileAppService.listReleases(platform));
    }

    @PostMapping("/releases")
    @SaCheckPermission("system:config:edit")
    @RepeatSubmit
    @SysLog("发布移动App客户端版本")
    public R<MobileAppReleaseVO> publishRelease(@Valid @RequestBody MobileAppReleaseSaveDTO dto) {
        return R.ok(mobileAppService.publishRelease(dto));
    }
}
