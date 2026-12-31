package com.cloudflow.workflow.inner;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.report.ReportQuery;
import com.cloudflow.common.core.report.ReportResult;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.workflow.service.integration.WorkflowReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/inner/workflow/report")
@RequiredArgsConstructor
public class WorkflowReportController {

    private final WorkflowReportService reportService;

    @PostMapping("/{code}/query")
    @RepeatSubmit.Disabled
    @Inner(allowedServices = "cloudflow-auth")
    public R<ReportResult> query(@PathVariable("code") String code, @RequestBody ReportQuery input) {
        return R.ok(reportService.query(code, input));
    }
}
