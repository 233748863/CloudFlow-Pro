package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.utils.IpUtils;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.redis.core.SysConfigHelper;
import com.cloudflow.oa.config.properties.OaProperties;
import com.cloudflow.oa.domain.FrontendErrorLog;
import com.cloudflow.oa.domain.OaRiskAlert;
import com.cloudflow.oa.domain.OaTraceEvent;
import com.cloudflow.oa.domain.dto.AuditEventQueryDTO;
import com.cloudflow.oa.domain.dto.FrontendErrorReportRequest;
import com.cloudflow.oa.domain.dto.OaRiskAssignDTO;
import com.cloudflow.oa.domain.dto.OaRiskStatsDTO;
import com.cloudflow.oa.domain.dto.OaRiskStatusDTO;
import com.cloudflow.oa.domain.dto.RiskAlertRequest;
import com.cloudflow.oa.domain.dto.TimelineDiffDTO;
import com.cloudflow.oa.domain.dto.TimelineEventDTO;
import com.cloudflow.oa.domain.vo.RiskAlertVO;
import com.cloudflow.oa.service.IFrontendErrorLogService;
import com.cloudflow.oa.service.IOaRiskAlertService;
import com.cloudflow.oa.service.IOaTraceEventService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * OA 风险预警、审计台账、业务时间线与前端错误上报统一治理控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class OaGovernanceController {

    private static final int DEFAULT_EXPORT_LIMIT = 5000;

    private final IOaRiskAlertService oaRiskAlertService;
    private final IOaTraceEventService oaTraceEventService;
    private final SysConfigHelper sysConfigHelper;
    private final IFrontendErrorLogService frontendErrorLogService;
    private final OaProperties oaProperties;

    // ==================== 风险中心 ====================

    @GetMapping("/risk/list")
    @SaCheckPermission("oa:risk:list")
    public R<PageResult<RiskAlertVO>> riskList(RiskAlertRequest query, PageQuery pageQuery) {
        PageResult<OaRiskAlert> page = oaRiskAlertService.queryPage(query.toEntity(), pageQuery);
        List<RiskAlertVO> items = page.getItems().stream().map(RiskAlertVO::from).toList();
        return R.ok(new PageResult<>(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @GetMapping("/risk/stats")
    @SaCheckPermission("oa:risk:list")
    public R<OaRiskStatsDTO> riskStats() {
        return R.ok(oaRiskAlertService.getStats());
    }

    @SysLog("人工标记风险")
    @RepeatSubmit
    @PostMapping("/risk/manual")
    @SaCheckPermission("oa:risk:add")
    public R<Void> manualRisk(@RequestBody RiskAlertRequest request) {
        try {
            return R.result(oaRiskAlertService.createManualRisk(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("更新风险状态")
    @PutMapping("/risk/{id}/status")
    @SaCheckPermission("oa:risk:status")
    public R<Void> updateRiskStatus(@PathVariable("id") Long id, @RequestBody OaRiskStatusDTO dto) {
        try {
            return R.result(oaRiskAlertService.updateRiskStatus(id, dto));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("指派风险")
    @PutMapping("/risk/{id}/assign")
    @SaCheckPermission("oa:risk:assign")
    public R<Void> assignRisk(@PathVariable("id") Long id, @RequestBody OaRiskAssignDTO dto) {
        try {
            return R.result(oaRiskAlertService.assignRisk(id, dto));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 审计事件台账 ====================

    @GetMapping("/audit/events")
    @SaCheckPermission("system:audit:events")
    public R<PageResult<TimelineEventDTO>> listAuditEvents(
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) Long businessId,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String operatorName,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime beginTime,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<OaTraceEvent> page = oaTraceEventService.queryAuditEvents(buildAuditQuery(businessType, businessId,
                eventType, operatorName, beginTime, endTime, pageNum, pageSize));
        List<TimelineEventDTO> records = page.getRecords().stream().map(TimelineEventDTO::from).toList();
        return R.ok(new PageResult<>(records, page.getTotal(), page.getCurrent(), page.getSize()));
    }

    @GetMapping("/audit/events/export")
    @SaCheckPermission("system:audit:events")
    public void exportAuditEvents(
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) Long businessId,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String operatorName,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime beginTime,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
            HttpServletResponse response) throws IOException {
        int limit = sysConfigHelper.getConfigInt("sys.oa.audit.exportLimit", DEFAULT_EXPORT_LIMIT);
        AuditEventQueryDTO query = buildAuditQuery(businessType, businessId, eventType, operatorName,
                beginTime, endTime, 1, limit + 1);
        Page<OaTraceEvent> page = oaTraceEventService.queryAuditEvents(query);
        if (page.getTotal() > limit || page.getRecords().size() > limit) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":500,\"msg\":\"导出结果超过" + limit + "条，请缩小筛选范围\"}");
            return;
        }
        String fileName = URLEncoder.encode("oa_audit_events.csv", StandardCharsets.UTF_8);
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + fileName);
        response.getWriter().write('\ufeff');
        response.getWriter().write("ID,业务类型,业务ID,事件类型,标题,内容,操作人,事件时间\n");
        for (OaTraceEvent event : page.getRecords()) {
            response.getWriter().write(toCsvLine(Arrays.asList(
                    event.getId(), event.getBusinessType(), event.getBusinessId(), event.getEventType(),
                    event.getEventTitle(), event.getEventContent(), event.getOperatorName(), event.getEventTime())));
        }
    }

    // ==================== 业务时间线 ====================

    @GetMapping("/timeline")
    @SaCheckPermission("system:audit:events")
    public R<List<TimelineEventDTO>> listTimeline(@RequestParam(required = false) String businessType,
            @RequestParam(required = false) Long businessId,
            @RequestParam(required = false) String relatedType,
            @RequestParam(required = false) Long relatedId,
            @RequestParam(defaultValue = "20") Integer limit) {
        return R.ok(oaTraceEventService.listByFilter(businessType, businessId, relatedType, relatedId, limit)
                .stream().map(TimelineEventDTO::from).toList());
    }

    @GetMapping("/timeline/{id}/diff")
    @SaCheckPermission("system:audit:events")
    public R<TimelineDiffDTO> timelineDiff(@PathVariable Long id) {
        TimelineDiffDTO diff = oaTraceEventService.diff(id);
        return diff == null ? R.fail("时间线事件不存在") : R.ok(diff);
    }

    // ==================== 前端错误上报 ====================

    @PostMapping("/error-report")
    @RepeatSubmit(interval = 1000, includeArgs = false, message = "错误上报过于频繁，请稍后再试")
    @SaCheckPermission("oa:error-report:create")
    public R<Void> reportError(@RequestBody FrontendErrorReportRequest requestBody, HttpServletRequest request) {
        try {
            if (!Boolean.TRUE.equals(oaProperties.getErrorReport().getEnabled())) {
                return R.ok();
            }
            FrontendErrorLog errorLog = requestBody.toEntity();
            if (!isAllowedErrorReport(errorLog)) {
                log.warn("拒绝不符合上报规则的前端错误");
                return R.ok();
            }
            frontendErrorLogService.reportError(errorLog, IpUtils.getIpAddr(request));
        } catch (Exception e) {
            log.error("处理前端错误上报失败: {}", e.getClass().getSimpleName());
        }
        return R.ok();
    }

    private AuditEventQueryDTO buildAuditQuery(String businessType, Long businessId, String eventType,
            String operatorName, LocalDateTime beginTime, LocalDateTime endTime, Integer pageNum, Integer pageSize) {
        AuditEventQueryDTO query = new AuditEventQueryDTO();
        query.setBusinessType(businessType);
        query.setBusinessId(businessId);
        query.setEventType(eventType);
        query.setOperatorName(operatorName);
        query.setBeginTime(beginTime);
        query.setEndTime(endTime);
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        return query;
    }

    private String toCsvLine(List<Object> values) {
        return values.stream().map(this::escapeCsv).reduce((left, right) -> left + "," + right).orElse("") + "\n";
    }

    private String escapeCsv(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    private boolean isAllowedErrorReport(FrontendErrorLog errorLog) {
        if (errorLog == null || !StringUtils.hasText(errorLog.getMessage())) {
            return false;
        }
        if (UserContext.getUserId() != null) {
            return true;
        }
        String allowAnonymousPath = oaProperties.getErrorReport().getAllowAnonymousPath();
        if (!StringUtils.hasText(allowAnonymousPath)) {
            return true;
        }
        return StringUtils.hasText(errorLog.getUrl()) && errorLog.getUrl().contains(allowAnonymousPath);
    }
}
