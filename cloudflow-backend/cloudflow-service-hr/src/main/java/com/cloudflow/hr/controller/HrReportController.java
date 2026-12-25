package com.cloudflow.hr.controller;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.report.ReportQuery;
import com.cloudflow.common.core.report.ReportResult;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.hr.service.HrReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/inner/hr/report")
@RequiredArgsConstructor
public class HrReportController {

    private final HrReportService service;

    @PostMapping("/{code}/query")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    public R<ReportResult> query(@PathVariable String code, @RequestBody ReportQuery input) {
        return R.ok(service.query(code, input));
    }
}
