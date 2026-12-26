package com.cloudflow.oa.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.oa.domain.vo.FrontendErrorTraceVO;
import com.cloudflow.oa.mapper.FrontendErrorLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 内部可观测性查询接口：供 cloudflow-auth 按 traceId 分页读取前端错误日志，消除跨库直查 oa_frontend_error_log。
 */
@RestController
@RequestMapping("/inner/oa/observability")
@RequiredArgsConstructor
public class InnerOaObservabilityController {

    private final FrontendErrorLogMapper frontendErrorLogMapper;

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/frontend-trace")
    public R<PageResult<FrontendErrorTraceVO>> frontendTrace(@RequestParam("tenantId") Long tenantId,
                                                             @RequestParam("traceId") String traceId,
                                                             @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
                                                             @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        int safePageNum = Math.max(1, Math.min(pageNum, 100000));
        int safePageSize = Math.max(1, Math.min(pageSize, 200));
        Page<FrontendErrorTraceVO> page = frontendErrorLogMapper.selectByTraceIdPage(
                new Page<>(safePageNum, safePageSize), tenantId, traceId);
        return R.ok(PageResult.build(page));
    }
}
