package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.oa.domain.vo.report.AssetReportVO;
import com.cloudflow.oa.domain.vo.report.ContractReportVO;
import com.cloudflow.oa.domain.vo.report.ProjectEffortReportVO;
import com.cloudflow.oa.domain.vo.report.ProjectReportVO;
import com.cloudflow.oa.domain.vo.report.RfqReportVO;
import com.cloudflow.oa.domain.vo.report.SupplierReportVO;
import com.cloudflow.oa.service.impl.OaOperationsReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * OA 经营统计报表 Controller（全强类型 VO）。
 */
@RestController
@RequestMapping("/reports")
@RequiredArgsConstructor
public class OaOperationsReportController {

    private final OaOperationsReportService reports;

    @GetMapping("/assets")
    @SaCheckPermission("oa:asset:report")
    public R<AssetReportVO> assets(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return R.ok(reports.assets(from, to));
    }

    @GetMapping("/suppliers")
    @SaCheckPermission("oa:supplier:report")
    public R<SupplierReportVO> suppliers(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return R.ok(reports.suppliers(from, to));
    }

    @GetMapping("/projects")
    @SaCheckPermission({"oa:project:report", "oa:activity-cost:list"})
    public R<ProjectReportVO> projects(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return R.ok(reports.projects(from, to));
    }

    @GetMapping("/projects/effort")
    @SaCheckPermission("oa:project:report")
    public R<ProjectEffortReportVO> projectEffort(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return R.ok(reports.projectEffort(from, to));
    }

    @GetMapping("/contracts")
    @SaCheckPermission("oa:contract:report")
    public R<ContractReportVO> contracts(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return R.ok(reports.contracts(from, to));
    }

    @GetMapping("/rfqs")
    @SaCheckPermission({"oa:rfq:report", "oa:rfq:comparison"})
    public R<RfqReportVO> rfqs(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return R.ok(reports.rfqs(from, to));
    }
}
