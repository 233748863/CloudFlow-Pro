package com.cloudflow.workflow.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.workflow.domain.dto.form.FormDtos.CalcDurationReq;
import com.cloudflow.workflow.domain.dto.form.FormDtos.FormCloneReq;
import com.cloudflow.workflow.domain.dto.form.FormDtos.FormQuery;
import com.cloudflow.workflow.domain.dto.form.FormDtos.FormRecordQuery;
import com.cloudflow.workflow.domain.dto.form.FormDtos.FormRollbackReq;
import com.cloudflow.workflow.domain.dto.form.FormDtos.FormSaveReq;
import com.cloudflow.workflow.domain.dto.form.FormDtos.LinkageResolveReq;
import com.cloudflow.workflow.domain.vo.form.FormVos.CalcDurationVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormDetailVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormFileMetaVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormItemVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormLedgerResponseVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormSummaryStatsVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormVersionDiffVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormVersionVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.LinkageResolveVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.ReferenceOptionVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.SubTableParseVO;
import com.cloudflow.workflow.service.form.FormDataLedgerService;
import com.cloudflow.workflow.service.form.FormFileService;
import com.cloudflow.workflow.service.form.FormLinkageService;
import com.cloudflow.workflow.service.form.FormManageService;
import com.cloudflow.workflow.service.form.FormReferenceService;
import com.cloudflow.workflow.service.sla.SlaClockCalculator;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 低代码表单、版本对比回滚、数据源与数据联动、子表导入、独立表单台账与附件 REST v2 控制器。
 */
@RestController
@RequestMapping("/v2/forms")
@RequiredArgsConstructor
public class FormController {

    private final FormManageService formManageService;
    private final FormReferenceService referenceService;
    private final FormLinkageService linkageService;
    private final FormDataLedgerService ledgerService;
    private final FormFileService fileService;
    private final SlaClockCalculator slaClockCalculator;

    @GetMapping("/stats")
    @SaCheckPermission("workflow:form:list")
    public R<FormSummaryStatsVO> stats() {
        return R.ok(formManageService.summaryStats(UserContext.getTenantId()));
    }

    @GetMapping
    @SaCheckPermission("workflow:form:list")
    public R<PageResult<FormItemVO>> list(@ModelAttribute FormQuery query) {
        return R.ok(formManageService.pageForms(UserContext.getTenantId(), query));
    }

    @GetMapping("/{formId}")
    @SaCheckPermission("workflow:form:list")
    public R<FormDetailVO> detail(@PathVariable("formId") String formId,
                                  @RequestParam(value = "versionNo", required = false) Integer versionNo) {
        return R.ok(formManageService.getDetail(UserContext.getTenantId(), formId, versionNo));
    }

    @PostMapping
    @SaCheckPermission("workflow:form:edit")
    @RepeatSubmit
    @SysLog("新建低代码表单")
    public R<FormDetailVO> create(@RequestBody FormSaveReq req) {
        return R.ok(formManageService.createForm(UserContext.getTenantId(), req));
    }

    @PutMapping("/{formId}")
    @SaCheckPermission("workflow:form:edit")
    @SysLog("更新低代码表单")
    public R<FormDetailVO> update(@PathVariable("formId") String formId, @RequestBody FormSaveReq req) {
        return R.ok(formManageService.updateForm(UserContext.getTenantId(), formId, req));
    }

    @PostMapping("/{formId}/clone")
    @SaCheckPermission("workflow:form:edit")
    @RepeatSubmit
    @SysLog("克隆低代码表单")
    public R<FormDetailVO> cloneForm(@PathVariable("formId") String formId,
                                     @RequestBody(required = false) FormCloneReq req) {
        return R.ok(formManageService.cloneForm(UserContext.getTenantId(), formId, req));
    }

    @DeleteMapping("/{formId}")
    @SaCheckPermission("workflow:form:remove")
    @SysLog("删除低代码表单")
    public R<Void> delete(@PathVariable("formId") String formId) {
        formManageService.deleteForm(UserContext.getTenantId(), formId);
        return R.ok();
    }

    @GetMapping("/{formId}/versions")
    @SaCheckPermission("workflow:form:list")
    public R<List<FormVersionVO>> versions(@PathVariable("formId") String formId) {
        return R.ok(formManageService.listVersions(UserContext.getTenantId(), formId));
    }

    @GetMapping("/{formId}/versions/compare")
    @SaCheckPermission("workflow:form:list")
    public R<FormVersionDiffVO> compareVersions(@PathVariable("formId") String formId,
                                                @RequestParam("fromVersionNo") int fromVersionNo,
                                                @RequestParam("toVersionNo") int toVersionNo) {
        return R.ok(formManageService.compareVersions(UserContext.getTenantId(), formId, fromVersionNo, toVersionNo));
    }

    @PostMapping("/{formId}/versions/rollback")
    @SaCheckPermission("workflow:form:publish")
    @RepeatSubmit
    @SysLog("回滚低代码表单版本")
    public R<FormDetailVO> rollback(@PathVariable("formId") String formId, @RequestBody FormRollbackReq req) {
        return R.ok(formManageService.rollbackVersion(UserContext.getTenantId(), formId, req));
    }

    @GetMapping("/references/{type}")
    @SaCheckPermission("workflow:process:start")
    public R<List<ReferenceOptionVO>> references(
            @PathVariable("type") String type,
            @RequestParam(value = "dictType", required = false) String dictType,
            @RequestParam(value = "processKeys", required = false) String processKeys,
            @RequestParam(value = "sourceProcessKey", required = false) String sourceProcessKey,
            @RequestParam(value = "keyword", required = false) String keyword) {
        return R.ok(referenceService.resolve(
                UserContext.getTenantId(), type, dictType, processKeys, sourceProcessKey, keyword));
    }

    @PostMapping("/calc-duration")
    @SaCheckPermission("workflow:process:start")
    @RepeatSubmit.Disabled
    public R<CalcDurationVO> calcDuration(@RequestBody CalcDurationReq req) {
        LocalDateTime start = parseFlexibleDateTime(req.getStartTime(), false);
        LocalDateTime end = parseFlexibleDateTime(req.getEndTime(), true);
        boolean useHoliday = !Boolean.FALSE.equals(req.getUseHolidayCalendar());
        return R.ok(slaClockCalculator.calculateDuration(start, end, req.getGranularity(), useHoliday, UserContext.getUserId()));
    }

    @PostMapping("/linkage-resolve")
    @SaCheckPermission("workflow:process:start")
    @RepeatSubmit.Disabled
    public R<LinkageResolveVO> linkageResolve(@RequestBody LinkageResolveReq req) {
        return R.ok(linkageService.resolve(UserContext.getTenantId(), req));
    }

    @GetMapping("/{formId}/subtable/{fieldId}/template")
    @SaCheckPermission("workflow:process:start")
    public void subTableTemplate(@PathVariable("formId") String formId,
                                 @PathVariable("fieldId") String fieldId,
                                 HttpServletResponse response) {
        ledgerService.downloadSubTableTemplate(UserContext.getTenantId(), formId, fieldId, response);
    }

    @PostMapping("/{formId}/subtable/{fieldId}/import-parse")
    @SaCheckPermission("workflow:process:start")
    @RepeatSubmit.Disabled
    public R<SubTableParseVO> parseSubTableExcel(@PathVariable("formId") String formId,
                                                 @PathVariable("fieldId") String fieldId,
                                                 @RequestPart("file") MultipartFile file) {
        return R.ok(ledgerService.parseSubTableExcel(UserContext.getTenantId(), formId, fieldId, file));
    }

    @PostMapping("/{formId}/records/query")
    @SaCheckPermission("workflow:form:data:view")
    @RepeatSubmit.Disabled
    public R<FormLedgerResponseVO> queryRecords(@PathVariable("formId") String formId,
                                                @RequestBody(required = false) FormRecordQuery query) {
        return R.ok(ledgerService.queryRecords(UserContext.getTenantId(), formId, query));
    }

    @PostMapping("/{formId}/records/export")
    @SaCheckPermission("workflow:form:data:export")
    @RepeatSubmit.Disabled
    @SysLog("导出低代码表单数据台账")
    public void exportRecords(@PathVariable("formId") String formId,
                              @RequestBody(required = false) FormRecordQuery query,
                              HttpServletResponse response) {
        ledgerService.exportRecordsExcel(UserContext.getTenantId(), formId, query, response);
    }

    @PostMapping("/files")
    @SaCheckPermission("workflow:process:start")
    @RepeatSubmit.Disabled
    public R<FormFileMetaVO> uploadFile(@RequestPart("file") MultipartFile file,
                                        @RequestParam(value = "definitionId", required = false) String definitionId,
                                        @RequestParam(value = "instanceId", required = false) String instanceId,
                                        @RequestParam(value = "fieldPath", required = false) String fieldPath) {
        return R.ok(fileService.upload(file, definitionId, instanceId, fieldPath));
    }

    @GetMapping("/files/{fileId}/download")
    @SaCheckPermission("workflow:task:list")
    public void downloadFile(@PathVariable("fileId") Long fileId, HttpServletResponse response) {
        fileService.download(UserContext.getTenantId(), fileId, response);
    }

    private LocalDateTime parseFlexibleDateTime(String raw, boolean endOfDay) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.trim();
        if (text.length() == 10) {
            return endOfDay ? LocalDate.parse(text).atTime(18, 0) : LocalDate.parse(text).atTime(9, 0);
        }
        return LocalDateTime.parse(text.replace(" ", "T"));
    }
}
