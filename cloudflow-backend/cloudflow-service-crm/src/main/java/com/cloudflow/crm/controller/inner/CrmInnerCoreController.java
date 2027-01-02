package com.cloudflow.crm.controller.inner;

import cn.dev33.satoken.stp.StpUtil;
import com.cloudflow.common.core.domain.ParticipantBusy;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.file.CrmFileDownloadTypes;
import com.cloudflow.common.core.file.FilePreviewBinding;
import com.cloudflow.common.core.file.FilePreviewReferences;
import com.cloudflow.common.core.file.FilePreviewRequest;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.message.api.MessageAttachment;
import com.cloudflow.common.message.api.MessageDeliveryResult;
import com.cloudflow.common.message.api.MessageSourceCheck;
import com.cloudflow.common.message.api.MessageSourceResult;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.security.file.FilePreviewAccess;
import com.cloudflow.common.tenant.TenantBroker;
import com.cloudflow.crm.domain.CrmActivity;
import com.cloudflow.crm.domain.CrmEmailRecord;
import com.cloudflow.crm.domain.dto.ReceivableInvoiceSyncDTO;
import com.cloudflow.crm.domain.vo.CrmPerformanceSummaryVO;
import com.cloudflow.crm.mapper.CrmActivityMapper;
import com.cloudflow.crm.service.ICrmPerformanceQueryService;
import com.cloudflow.crm.service.ICrmReceivableService;
import com.cloudflow.crm.service.deal.CrmContractPerformanceService;
import com.cloudflow.crm.service.email.CrmEmailMessageSourceService;
import com.cloudflow.crm.service.email.archive.CrmEmailArchiveAccess;
import com.cloudflow.crm.service.email.archive.CrmEmailArchiveFiles;
import com.cloudflow.crm.service.email.archive.CrmEmailArchiveService;
import com.cloudflow.crm.service.email.archive.CrmEmailArchiveSource;
import com.cloudflow.crm.service.impl.CrmActivityMessageSourceService;
import com.cloudflow.crm.service.impl.CrmFinancePublicationService;
import com.cloudflow.crm.service.impl.CrmParticipantBusyService;
import com.cloudflow.crm.service.impl.CrmPortalTicketManagement;
import com.cloudflow.crm.service.opportunity.CrmOpportunityReminderService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/inner/crm")
@RequiredArgsConstructor
public class CrmInnerCoreController {

    private static final String HR_CALLERS =
            "${cloudflow.security.inner.crm.performance-callers:cloudflow-service-hr}";
    private static final String OA_RECEIVABLE_CALLERS =
            "${cloudflow.security.inner.crm.receivable-callers:cloudflow-service-oa}";

    private final CrmParticipantBusyService busyService;
    private final CrmContractPerformanceService contractPerformance;
    private final ICrmPerformanceQueryService crmPerformanceQueryService;
    private final ICrmReceivableService crmReceivableService;
    private final CrmEmailArchiveSource emailArchiveSource;
    private final CrmEmailArchiveAccess emailArchiveAccess;
    private final CrmEmailArchiveFiles emailArchiveFiles;
    private final CrmEmailArchiveService emailArchiveService;
    private final CrmPortalTicketManagement portalTicketManagement;
    private final CrmFinancePublicationService financePublicationService;
    private final CrmEmailMessageSourceService emailMessageSources;
    private final CrmOpportunityReminderService opportunityReminders;
    private final CrmActivityMessageSourceService activityMessageSources;
    private final CrmActivityMapper activityMapper;

    public record SourceRequest(String eventId) { }

    public record AutomationActivityRequest(
            Long tenantId,
            Long customerId,
            String customerName,
            String subject,
            String description,
            Long ownerId,
            String ownerName) { }

    @GetMapping("/activity/participant-busy")
    @Inner(allowedServices = "cloudflow-service-oa")
    public R<List<ParticipantBusy>> participantBusy(@RequestParam("userIds") List<Long> userIds,
            @RequestParam("start") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime start,
            @RequestParam("end") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime end) {
        return R.ok(busyService.query(userIds, start, end));
    }

    @PostMapping("/deal-event/contract")
    @RepeatSubmit.Disabled
    @Inner(allowedServices = "cloudflow-service-oa")
    public R<Void> synchronizeContract(@RequestBody SourceRequest request) {
        contractPerformance.synchronize(request == null ? null : request.eventId());
        return R.ok();
    }

    @Inner(allowedServices = HR_CALLERS)
    @GetMapping("/performance/owners")
    public R<List<CrmPerformanceSummaryVO>> summarizeByOwner(
            @RequestParam(value = "ownerIds", required = false) List<Long> ownerIds,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "calculationBasis", defaultValue = "TEAM_V2") String calculationBasis,
            @RequestParam(value = "currency", defaultValue = "CNY") String currency) {
        return R.ok(crmPerformanceQueryService.summarizeByOwner(ownerIds, startDate, endDate, calculationBasis, currency));
    }

    @Inner(allowedServices = HR_CALLERS)
    @GetMapping("/performance/depts")
    public R<List<CrmPerformanceSummaryVO>> summarizeByDept(
            @RequestParam(value = "deptIds", required = false) List<Long> deptIds,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "calculationBasis", defaultValue = "TEAM_V2") String calculationBasis,
            @RequestParam(value = "currency", defaultValue = "CNY") String currency) {
        return R.ok(crmPerformanceQueryService.summarizeByDept(deptIds, startDate, endDate, calculationBasis, currency));
    }

    @Inner(allowedServices = HR_CALLERS)
    @GetMapping("/performance/top-owners")
    public R<List<CrmPerformanceSummaryVO>> topOwners(
            @RequestParam(value = "limit", defaultValue = "10") int limit,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "calculationBasis", defaultValue = "TEAM_V2") String calculationBasis,
            @RequestParam(value = "currency", defaultValue = "CNY") String currency) {
        return R.ok(crmPerformanceQueryService.topOwners(limit, startDate, endDate, calculationBasis, currency));
    }

    @Inner(allowedServices = HR_CALLERS)
    @GetMapping("/performance/top-depts")
    public R<List<CrmPerformanceSummaryVO>> topDepartments(
            @RequestParam(value = "limit", defaultValue = "10") int limit,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "calculationBasis", defaultValue = "TEAM_V2") String calculationBasis,
            @RequestParam(value = "currency", defaultValue = "CNY") String currency) {
        return R.ok(crmPerformanceQueryService.topDepartments(limit, startDate, endDate, calculationBasis, currency));
    }

    @Inner(allowedServices = {OA_RECEIVABLE_CALLERS})
    @PostMapping("/receivable/{id}/invoice-status")
    @RepeatSubmit.Disabled
    public R<Void> syncInvoiceStatus(@PathVariable("id") Long id,
            @RequestBody(required = false) ReceivableInvoiceSyncDTO syncDTO) {
        try {
            return R.result(crmReceivableService.syncInvoiceStatus(id, syncDTO));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/email/delivery-event")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "回写客户邮件真实投递状态", logParams = false)
    public R<Void> deliveryEvent(@RequestBody MessageDeliveryResult result) {
        emailArchiveSource.delivery(result);
        return R.ok();
    }

    @PostMapping("/file-download/authorize")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "核验客户邮件附件下载范围", logParams = false)
    public R<FilePreviewBinding> authorizeFileDownload(@RequestBody FilePreviewRequest request) {
        FilePreviewAccess.requireSession();
        request.validated();
        if (!CrmFileDownloadTypes.ALL.contains(request.bizType()) || request.fileId() == null) {
            throw FilePreviewReferences.denied();
        }
        if ("CRM_PORTAL_TICKET".equals(request.bizType())) {
            StpUtil.checkPermission("crm:ticket:list");
            portalTicketManagement.authorizeDownload(request.businessId(), request.fileId());
            String reference = "/api/auth/system/file/" + request.fileId() + "/content";
            FilePreviewReferences.choose(request, List.of(reference));
            return R.ok(new FilePreviewBinding(reference, request.bizType() + ":" + request.bizId()));
        }
        CrmEmailRecord record = emailArchiveAccess.record(emailArchiveAccess.current("crm:email:list"), request.businessId());
        if (record.getAttachmentFileIds() == null || !record.getAttachmentFileIds().contains(request.fileId())) {
            throw FilePreviewReferences.denied();
        }
        emailArchiveFiles.info(record.getBizType(), record.getBizId(), List.of(request.fileId()));
        String reference = "/api/auth/system/file/" + request.fileId() + "/content";
        FilePreviewReferences.choose(request, List.of(reference));
        return R.ok(new FilePreviewBinding(reference, request.bizType() + ":" + record.getEmailId()
                + ":" + record.getBizType() + ":" + record.getBizId() + ":" + record.getUpdateTime()));
    }

    @PostMapping("/file-download/content")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "读取客户邮件私有下载附件", logParams = false)
    public ResponseEntity<byte[]> fileDownloadContent(@RequestBody FilePreviewRequest request) {
        authorizeFileDownload(request);
        if (!"CRM_EMAIL_ATTACHMENT".equals(request.bizType())) {
            throw FilePreviewReferences.denied();
        }
        return emailArchiveService.download(request.businessId(), request.fileId());
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/finance-publication/{id}/upload-scope")
    public R<Long> financePublicationUploadScope(@PathVariable Long id) {
        return R.ok(financePublicationService.uploadScope(id));
    }

    @PostMapping("/message/verify")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "核实内部客户消息来源", logParams = false)
    public R<MessageSourceResult> verifyMessage(@RequestBody MessageSourceCheck request) {
        if (request != null && request.request() != null
                && CrmActivityMessageSourceService.BUSINESS_TYPE.equals(request.request().getBizType())) {
            return R.ok(activityMessageSources.verify(request));
        }
        if (request != null && request.request() != null
                && CrmEmailArchiveService.BUSINESS_TYPE.equals(request.request().getBizType())) {
            return R.ok(emailArchiveSource.verify(request));
        }
        return R.ok(request != null && request.request() != null
                && CrmOpportunityReminderService.BUSINESS_TYPE.equals(request.request().getBizType())
                ? opportunityReminders.verify(request)
                : emailMessageSources.verify(request));
    }

    @PostMapping("/message/attachments")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "读取内部客户邮件私有附件", logParams = false)
    public R<List<MessageAttachment>> messageAttachments(@RequestBody MessageSourceCheck request) {
        return R.ok(emailArchiveSource.attachments(request));
    }

    @PostMapping("/automation/activities")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "无代码自动化创建CRM跟进任务", logParams = false)
    public R<Long> createAutomationActivity(@RequestBody AutomationActivityRequest request) {
        if (request == null || request.tenantId() == null || request.tenantId() <= 0) {
            return R.fail("缺少有效租户ID");
        }
        return TenantBroker.applyAs(request.tenantId(), tid -> {
            LocalDateTime now = LocalDateTime.now();
            CrmActivity activity = new CrmActivity();
            activity.setTenantId(tid);
            activity.setActivityNo("HD" + System.currentTimeMillis());
            activity.setActivityType("TASK");
            activity.setSubject(request.subject() == null || request.subject().isBlank() ? "自动化跟进任务" : request.subject().trim());
            activity.setDescription(request.description() == null ? "" : request.description());
            activity.setStatus("PLANNED");
            activity.setPriority("MEDIUM");
            activity.setStartTime(now);
            activity.setEndTime(now.plusHours(2));
            activity.setAllDayFlag(0);
            activity.setDurationMinutes(120);
            activity.setOverdueFlag(0);
            activity.setBizType("CUSTOMER");
            activity.setBizId(request.customerId());
            activity.setCustomerId(request.customerId());
            activity.setCustomerName(request.customerName());
            activity.setOwnerId(request.ownerId() != null ? request.ownerId() : 1L);
            activity.setOwnerName(request.ownerName() != null && !request.ownerName().isBlank() ? request.ownerName() : "系统自动化");
            activity.setDeleted(0);
            activity.setVersion(0);
            activity.setCreateBy("system-auto");
            activity.setCreateTime(now);
            activity.setUpdateBy("system-auto");
            activity.setUpdateTime(now);
            activityMapper.insert(activity);
            return R.ok(activity.getActivityId());
        });
    }
}
