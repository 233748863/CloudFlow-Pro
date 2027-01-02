package com.cloudflow.auth.desktop.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import com.cloudflow.auth.desktop.dto.DesktopReleaseCreateDTO;
import com.cloudflow.auth.desktop.dto.DesktopReleaseStatusDTO;
import com.cloudflow.auth.desktop.service.DesktopReleaseService;
import com.cloudflow.auth.desktop.vo.DesktopInstallerUploadVO;
import com.cloudflow.auth.desktop.vo.DesktopReleaseCheckVO;
import com.cloudflow.auth.desktop.vo.DesktopReleaseVO;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.ratelimiter.annotation.RateLimiter;
import com.cloudflow.common.ratelimiter.enums.LimitType;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 私有化 Windows 桌面客户端版本发布与在线更新控制器（V2-DESK-03 / V2-DESK-04）。
 */
@RestController
@RequiredArgsConstructor
public class DesktopReleaseController {

    private final DesktopReleaseService desktopReleaseService;

    /**
     * 网关匿名白名单接口：Windows 桌面端启动/定时检查最新版本与提示/强制升级策略。
     */
    @GetMapping("/desktop/release/latest")
    @SaIgnore
    @RateLimiter(time = 60, count = 120, limitType = LimitType.IP)
    public R<DesktopReleaseCheckVO> checkLatestRelease(
            @RequestParam(defaultValue = "x64") String arch,
            @RequestParam(defaultValue = "0") Integer currentVersionCode,
            @RequestParam(required = false) String tenantCode) {
        return R.ok(desktopReleaseService.checkLatestRelease(
                arch, currentVersionCode, tenantCode, UserContext.getTenantId()));
    }

    /**
     * 网关匿名白名单受限接口：仅允许下载状态为 PUBLISHED 且绑定的桌面端安装包文件。
     */
    @GetMapping("/desktop/release/{releaseId}/download")
    @SaIgnore
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    public void downloadRelease(
            @PathVariable("releaseId") Long releaseId,
            HttpServletResponse response) {
        desktopReleaseService.streamReleaseDownload(releaseId, response);
    }

    @GetMapping("/system/desktop/releases")
    @SaCheckPermission("system:desktop-release:list")
    public R<List<DesktopReleaseVO>> listReleases(
            @RequestParam(required = false) String arch,
            @RequestParam(required = false) String status) {
        return R.ok(desktopReleaseService.listReleases(arch, status));
    }

    @PostMapping("/system/desktop/releases/upload")
    @SaCheckPermission("system:desktop-release:manage")
    @RepeatSubmit
    @SysLog(value = "上传Windows桌面客户端安装包", logParams = false)
    public R<DesktopInstallerUploadVO> uploadInstaller(@RequestParam("file") MultipartFile file) {
        return R.ok(desktopReleaseService.uploadInstaller(file));
    }

    @PostMapping("/system/desktop/releases")
    @SaCheckPermission("system:desktop-release:manage")
    @RepeatSubmit
    @SysLog("发布Windows桌面客户端版本")
    public R<DesktopReleaseVO> createRelease(@Valid @RequestBody DesktopReleaseCreateDTO dto) {
        return R.ok(desktopReleaseService.createRelease(dto));
    }

    @PutMapping("/system/desktop/releases/{releaseId}/status")
    @SaCheckPermission("system:desktop-release:manage")
    @RepeatSubmit
    @SysLog("变更Windows桌面客户端版本状态")
    public R<DesktopReleaseVO> updateReleaseStatus(
            @PathVariable("releaseId") Long releaseId,
            @Valid @RequestBody DesktopReleaseStatusDTO dto) {
        return R.ok(desktopReleaseService.updateReleaseStatus(releaseId, dto));
    }
}
