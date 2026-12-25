package com.cloudflow.oa.controller.inner;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.constant.SecurityConstants;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.file.FilePreviewBinding;
import com.cloudflow.common.core.file.FilePreviewRequest;
import com.cloudflow.common.core.printing.PrintData;
import com.cloudflow.common.core.report.ReportQuery;
import com.cloudflow.common.core.report.ReportResult;
import com.cloudflow.common.core.search.BusinessSearchGroup;
import com.cloudflow.common.core.search.BusinessSearchQuery;
import com.cloudflow.common.datasource.runtime.DataSourceApplyRequest;
import com.cloudflow.common.datasource.runtime.DataSourceControlSignature;
import com.cloudflow.common.datasource.runtime.DataSourceInstanceIdentity;
import com.cloudflow.common.datasource.runtime.DataSourceRuntimeManager;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.ratelimiter.annotation.RateLimiter;
import com.cloudflow.common.ratelimiter.enums.LimitType;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.oa.service.impl.OaBusinessSearchService;
import com.cloudflow.oa.service.impl.OaFilePreviewService;
import com.cloudflow.oa.service.impl.OaPrintDataService;
import com.cloudflow.oa.service.impl.OaReportService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * OA 内部平台运行时接口（业务检索 / 动态数据源 / 附件预览下载 / 打印数据 / 报表查询）
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/inner/oa")
public class InnerPlatformRuntimeController {

    private final OaBusinessSearchService searchService;
    private final DataSourceControlSignature signature;
    private final DataSourceInstanceIdentity identity;
    private final DataSourceRuntimeManager runtime;
    private final OaFilePreviewService filePreviewService;
    private final OaPrintDataService printDataService;
    private final OaReportService reportService;

    @GetMapping("/search")
    @Inner(allowedServices = "cloudflow-auth")
    @SaCheckPermission("system:search:business")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.USER)
    public R<List<BusinessSearchGroup>> search(@RequestParam("keyword") String keyword,
            @RequestParam(value = "limitPerType", defaultValue = "5") int limitPerType) {
        return R.ok(searchService.search(new BusinessSearchQuery(keyword, limitPerType)));
    }

    @PostMapping("/data-source/apply")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "按获准版本应用动态数据源", logParams = false)
    public R<DataSourceRuntimeManager.ApplyResult> applyVersion(@RequestBody DataSourceApplyRequest command,
            HttpServletRequest request) {
        signature.verify("/inner/oa/data-source/apply", identity.key(),
                request.getHeader(SecurityConstants.FROM_SERVICE_HEADER), request.getRemoteAddr(),
                request.getHeader(DataSourceControlSignature.TIME_HEADER),
                request.getHeader(DataSourceControlSignature.NONCE_HEADER),
                request.getHeader(DataSourceControlSignature.TARGET_HEADER),
                request.getHeader(DataSourceControlSignature.SIGNATURE_HEADER), command);
        return R.ok(runtime.applyVersion(command));
    }

    @PostMapping("/file-preview/authorize")
    @Inner(allowedServices = "cloudflow-auth")
    @SaCheckPermission("system:file:preview")
    @RepeatSubmit.Disabled
    @SysLog(value = "核验OA附件预览范围", logParams = false)
    public R<FilePreviewBinding> authorize(@RequestBody FilePreviewRequest request) {
        return R.ok(filePreviewService.authorize(request));
    }

    @PostMapping("/file-preview/content")
    @Inner(allowedServices = "cloudflow-auth")
    @SaCheckPermission("system:file:preview")
    @RepeatSubmit.Disabled
    @SysLog(value = "读取OA私有预览附件", logParams = false)
    public ResponseEntity<byte[]> content(@RequestBody FilePreviewRequest request) {
        return filePreviewService.content(request);
    }

    @PostMapping("/file-preview/download-authorize")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "核验OA附件下载范围", logParams = false)
    public R<FilePreviewBinding> authorizeDownload(@RequestBody FilePreviewRequest request) {
        return R.ok(filePreviewService.authorizeDownload(request));
    }

    @PostMapping("/file-preview/download-content")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "读取OA私有下载附件", logParams = false)
    public ResponseEntity<byte[]> downloadContent(@RequestBody FilePreviewRequest request) {
        return filePreviewService.downloadContent(request);
    }

    @GetMapping("/print/EXPENSE_CLAIM/{id}")
    @Inner(allowedServices = "cloudflow-auth")
    @SaCheckPermission("oa:expense:list")
    @RepeatSubmit.Disabled
    @SysLog(value = "读取报销单打印数据", logParams = false)
    public R<PrintData> printExpense(@PathVariable Long id) {
        return R.ok(printDataService.expense(id));
    }

    @GetMapping("/print/PURCHASE_ORDER/{id}")
    @Inner(allowedServices = "cloudflow-auth")
    @SaCheckPermission("oa:purchase:list")
    @RepeatSubmit.Disabled
    @SysLog(value = "读取采购单打印数据", logParams = false)
    public R<PrintData> printPurchase(@PathVariable Long id) {
        return R.ok(printDataService.purchase(id));
    }

    @PostMapping("/report/{code}/query")
    @Inner(allowedServices = "cloudflow-auth")
    public R<ReportResult> queryReport(@PathVariable String code, @RequestBody ReportQuery input) {
        return R.ok(reportService.query(code, input));
    }
}
