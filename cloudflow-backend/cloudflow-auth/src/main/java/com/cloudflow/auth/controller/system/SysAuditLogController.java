package com.cloudflow.auth.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.vo.SysAuditLogVO;
import com.cloudflow.auth.service.SysLogQueryService;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 审计日志查询控制器。
 */
@RestController
@RequestMapping({"/system/logs/audits", "/system/audit-log"})
@RequiredArgsConstructor
public class SysAuditLogController {

    private final SysLogQueryService logQueryService;

    @GetMapping("/page")
    @SaCheckPermission("system:audit:list")
    public R<PageResult<SysAuditLogVO>> page(
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
            @RequestParam(value = "bizModule", required = false) String bizModule,
            @RequestParam(value = "auditName", required = false) String auditName,
            @RequestParam(value = "auditField", required = false) String auditField,
            @RequestParam(value = "createBy", required = false) String createBy,
            @RequestParam(value = "highRisk", required = false) Integer highRisk,
            @RequestParam(value = "riskLevel", required = false) String riskLevel,
            @RequestParam(value = "startTime", required = false) String startTime,
            @RequestParam(value = "endTime", required = false) String endTime) {
        return R.ok(logQueryService.auditLogPage(
                pageNum, pageSize, bizModule, auditName, auditField, createBy, highRisk, riskLevel, startTime, endTime));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("system:audit:list")
    public R<SysAuditLogVO> getById(@PathVariable("id") Long id) {
        return R.ok(logQueryService.auditLogById(id));
    }
}
