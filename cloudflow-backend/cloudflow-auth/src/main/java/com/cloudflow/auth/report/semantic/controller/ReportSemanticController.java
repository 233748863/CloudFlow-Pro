package com.cloudflow.auth.report.semantic.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.report.semantic.dto.ReportDrillHierarchySaveDTO;
import com.cloudflow.auth.report.semantic.dto.ReportMetricSaveDTO;
import com.cloudflow.auth.report.semantic.dto.ReportMetricValidateDTO;
import com.cloudflow.auth.report.semantic.dto.ReportSemanticFieldsBatchDTO;
import com.cloudflow.auth.report.semantic.service.ReportSemanticService;
import com.cloudflow.auth.report.semantic.vo.ReportDrillHierarchyVO;
import com.cloudflow.auth.report.semantic.vo.ReportMetricVO;
import com.cloudflow.auth.report.semantic.vo.ReportMetricValidateVO;
import com.cloudflow.auth.report.semantic.vo.ReportSemanticFieldVO;
import com.cloudflow.auth.report.semantic.vo.ReportSemanticOverviewVO;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * BI 受控语义指标层治理控制器（V2-BI-01）。
 */
@RestController
@RequestMapping("/system/reports/datasets/{datasetCode}/semantic")
@RequiredArgsConstructor
public class ReportSemanticController {

    private final ReportSemanticService reportSemanticService;

    @GetMapping
    @SaCheckPermission("system:report:semantic")
    public R<ReportSemanticOverviewVO> getOverview(@PathVariable String datasetCode) {
        return R.ok(reportSemanticService.getOverview(datasetCode));
    }

    @PutMapping("/fields")
    @SaCheckPermission("system:report:semantic")
    @RepeatSubmit
    @SysLog("保存BI数据集字段语义与业务口径")
    public R<List<ReportSemanticFieldVO>> saveSemanticFields(
            @PathVariable String datasetCode,
            @Valid @RequestBody ReportSemanticFieldsBatchDTO dto) {
        return R.ok(reportSemanticService.saveSemanticFields(datasetCode, dto));
    }

    @PostMapping("/metrics/validate")
    @SaCheckPermission("system:report:semantic")
    @RepeatSubmit.Disabled
    @SysLog("校验BI受控计算指标AST公式")
    public R<ReportMetricValidateVO> validateMetric(
            @PathVariable String datasetCode,
            @Valid @RequestBody ReportMetricValidateDTO dto) {
        return R.ok(reportSemanticService.validateMetric(datasetCode, dto));
    }

    @PostMapping("/metrics")
    @SaCheckPermission("system:report:semantic")
    @RepeatSubmit
    @SysLog("保存BI受控计算指标")
    public R<ReportMetricVO> saveMetric(
            @PathVariable String datasetCode,
            @Valid @RequestBody ReportMetricSaveDTO dto) {
        return R.ok(reportSemanticService.saveMetric(datasetCode, dto));
    }

    @DeleteMapping("/metrics/{metricId}")
    @SaCheckPermission("system:report:semantic")
    @SysLog("删除BI受控计算指标")
    public R<Void> deleteMetric(
            @PathVariable String datasetCode,
            @PathVariable Long metricId) {
        reportSemanticService.deleteMetric(datasetCode, metricId);
        return R.ok();
    }

    @PostMapping("/hierarchies")
    @SaCheckPermission("system:report:semantic")
    @RepeatSubmit
    @SysLog("保存BI维度下钻层级路径")
    public R<ReportDrillHierarchyVO> saveDrillHierarchy(
            @PathVariable String datasetCode,
            @Valid @RequestBody ReportDrillHierarchySaveDTO dto) {
        return R.ok(reportSemanticService.saveDrillHierarchy(datasetCode, dto));
    }

    @DeleteMapping("/hierarchies/{hierarchyId}")
    @SaCheckPermission("system:report:semantic")
    @SysLog("删除BI维度下钻层级路径")
    public R<Void> deleteDrillHierarchy(
            @PathVariable String datasetCode,
            @PathVariable Long hierarchyId) {
        reportSemanticService.deleteDrillHierarchy(datasetCode, hierarchyId);
        return R.ok();
    }
}
