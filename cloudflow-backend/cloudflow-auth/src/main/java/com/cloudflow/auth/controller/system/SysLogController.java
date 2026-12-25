package com.cloudflow.auth.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.vo.LogTrendPointVO;
import com.cloudflow.auth.domain.vo.SysOperationLogVO;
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
 * 操作日志查询控制器（只读不可篡改，已移除 410 GONE 删除路由）。
 */
@RestController
@RequestMapping({"/system/logs/operations", "/system/log"})
@RequiredArgsConstructor
public class SysLogController {

    private final SysLogQueryService logQueryService;

    @GetMapping("/page")
    @SaCheckPermission("system:log:list")
    public R<PageResult<SysOperationLogVO>> page(
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
            @RequestParam(value = "logType", required = false) String logType,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "createBy", required = false) String createBy,
            @RequestParam(value = "startTime", required = false) String startTime,
            @RequestParam(value = "endTime", required = false) String endTime) {
        return R.ok(logQueryService.operationLogPage(pageNum, pageSize, logType, title, createBy, startTime, endTime));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("system:log:list")
    public R<SysOperationLogVO> getById(@PathVariable("id") Long id) {
        return R.ok(logQueryService.operationLogById(id));
    }

    @GetMapping("/trend")
    @SaCheckPermission("system:log:list")
    public R<List<LogTrendPointVO>> trend() {
        return R.ok(logQueryService.operationLogTrend());
    }
}
