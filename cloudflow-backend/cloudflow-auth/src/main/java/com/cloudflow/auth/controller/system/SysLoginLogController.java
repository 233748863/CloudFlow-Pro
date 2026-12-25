package com.cloudflow.auth.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.vo.LogTrendPointVO;
import com.cloudflow.auth.domain.vo.SysLoginLogVO;
import com.cloudflow.auth.service.SysLogQueryService;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 登录日志查询控制器（直接读取 sys_user_login_history 真实登录历史，已移除 410 GONE 删除路由）。
 */
@RestController
@RequestMapping({"/system/logs/logins", "/system/login-log"})
@RequiredArgsConstructor
public class SysLoginLogController {

    private final SysLogQueryService logQueryService;

    @GetMapping("/page")
    @SaCheckPermission("system:login-log:list")
    public R<PageResult<SysLoginLogVO>> page(
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
            @RequestParam(value = "username", required = false) String username,
            @RequestParam(value = "createBy", required = false) String createBy,
            @RequestParam(value = "loginIp", required = false) String loginIp,
            @RequestParam(value = "remoteAddr", required = false) String remoteAddr,
            @RequestParam(value = "startTime", required = false) String startTime,
            @RequestParam(value = "endTime", required = false) String endTime) {
        String effectiveUser = username != null && !username.isBlank() ? username : createBy;
        String effectiveIp = loginIp != null && !loginIp.isBlank() ? loginIp : remoteAddr;
        return R.ok(logQueryService.loginLogPage(pageNum, pageSize, effectiveUser, effectiveIp, startTime, endTime));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("system:login-log:list")
    public R<SysLoginLogVO> getById(@PathVariable("id") Long id) {
        return R.ok(logQueryService.loginLogById(id));
    }

    @GetMapping("/trend")
    @SaCheckPermission("system:login-log:list")
    public R<List<LogTrendPointVO>> trend() {
        return R.ok(logQueryService.loginLogTrend());
    }
}
