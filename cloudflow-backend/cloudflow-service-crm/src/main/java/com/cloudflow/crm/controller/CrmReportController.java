package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.report.ReportQuery;
import com.cloudflow.common.core.report.ReportResult;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.crm.domain.dto.CrmCompetitorSaveDTO;
import com.cloudflow.crm.domain.dto.CrmLostReasonSaveDTO;
import com.cloudflow.crm.domain.vo.CrmCompetitorVO;
import com.cloudflow.crm.domain.vo.CrmLostAnalysisReportVO;
import com.cloudflow.crm.domain.vo.CrmLostReasonVO;
import com.cloudflow.crm.domain.vo.CrmOpportunityLostDetailVO;
import com.cloudflow.crm.domain.vo.CrmProfileReportVO;
import com.cloudflow.crm.service.impl.CrmLostAnalysisService;
import com.cloudflow.crm.service.impl.CrmProfileReportService;
import com.cloudflow.crm.service.impl.CrmReportService;
import com.cloudflow.crm.support.CrmControllerConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * CRM 统计报表、丢单分析与客户/线索画像分析控制器（合并原 CrmLostAnalysisController、CrmProfileReportController）。
 */
@RestController
@RequiredArgsConstructor
public class CrmReportController {

    private final CrmReportService reportService;
    private final CrmLostAnalysisService lostAnalysisService;
    private final CrmProfileReportService profileReportService;

    @PostMapping("/inner/crm/report/{code}/query")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    public R<ReportResult> query(@PathVariable("code") String code, @RequestBody ReportQuery input) {
        return R.ok(reportService.query(code, input));
    }

    @GetMapping("/lost-analysis/reasons")
    @SaCheckPermission("crm:lost:list")
    public R<PageResult<CrmLostReasonVO>> reasons(PageQuery page) {
        return R.ok(CrmControllerConverter.mapPage(
                lostAnalysisService.reasons(page),
                CrmControllerConverter::toLostReasonVO));
    }

    @PostMapping("/lost-analysis/reason")
    @RepeatSubmit
    @SysLog("维护CRM丢单原因")
    @SaCheckPermission("crm:lost:edit")
    public R<Long> saveReason(@RequestBody CrmLostReasonSaveDTO reason) {
        return R.ok(lostAnalysisService.saveReason(CrmControllerConverter.toLostReasonEntity(reason)));
    }

    @GetMapping("/lost-analysis/competitors")
    @SaCheckPermission("crm:lost:list")
    public R<PageResult<CrmCompetitorVO>> competitors(PageQuery page) {
        return R.ok(CrmControllerConverter.mapPage(
                lostAnalysisService.competitors(page),
                CrmControllerConverter::toCompetitorVO));
    }

    @PostMapping("/lost-analysis/competitor")
    @RepeatSubmit
    @SysLog("维护CRM竞争对手")
    @SaCheckPermission("crm:lost:edit")
    public R<Long> saveCompetitor(@RequestBody CrmCompetitorSaveDTO competitor) {
        return R.ok(lostAnalysisService.saveCompetitor(CrmControllerConverter.toCompetitorEntity(competitor)));
    }

    @GetMapping("/lost-analysis/opportunity/{id}")
    @SaCheckPermission("crm:opportunity:list")
    public R<List<CrmOpportunityLostDetailVO>> details(@PathVariable("id") Long id) {
        return R.ok(CrmControllerConverter.mapList(
                lostAnalysisService.details(id),
                CrmControllerConverter::toOpportunityLostDetailVO));
    }

    @GetMapping("/lost-analysis/report")
    @SaCheckPermission("crm:lost:report")
    public R<CrmLostAnalysisReportVO> lostReport(
            @RequestParam(value = "start", required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate start,
            @RequestParam(value = "end", required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate end,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        LocalDate effectiveStart = start != null ? start : startDate;
        LocalDate effectiveEnd = end != null ? end : endDate;
        return R.ok(CrmControllerConverter.toLostAnalysisReportVO(
                lostAnalysisService.report(effectiveStart, effectiveEnd)));
    }

    @GetMapping("/profile-report")
    @SaCheckPermission("crm:profile:report")
    public R<CrmProfileReportVO> profileReport(@RequestParam(defaultValue = "territory") String dimension) {
        return R.ok(CrmControllerConverter.toProfileReportVO(profileReportService.report(dimension)));
    }
}
