package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.file.FilePreviewBinding;
import com.cloudflow.common.core.file.FilePreviewReferences;
import com.cloudflow.common.core.file.FilePreviewRequest;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.security.file.FilePreviewAccess;
import com.cloudflow.hr.domain.entity.HrCandidate;
import com.cloudflow.hr.domain.entity.HrDisputeArbitration;
import com.cloudflow.hr.domain.entity.HrDisputeMediation;
import com.cloudflow.hr.domain.entity.HrEmployeeContract;
import com.cloudflow.hr.domain.entity.HrEmployeeDocument;
import com.cloudflow.hr.domain.entity.HrLaborDispute;
import com.cloudflow.hr.domain.vo.attendance.HrAttendanceAppealVO;
import com.cloudflow.hr.mapper.HrCandidateMapper;
import com.cloudflow.hr.mapper.HrDisputeArbitrationMapper;
import com.cloudflow.hr.mapper.HrDisputeMediationMapper;
import com.cloudflow.hr.mapper.HrEmployeeContractMapper;
import com.cloudflow.hr.mapper.HrEmployeeDocumentMapper;
import com.cloudflow.hr.mapper.HrLaborDisputeMapper;
import com.cloudflow.hr.service.HrGrievanceAccessService;
import com.cloudflow.hr.service.HrRuleSupport;
import com.cloudflow.hr.service.IHrAttendanceAppealService;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/inner/hr/file-preview")
@RequiredArgsConstructor
public class HrFilePreviewController {

    private final HrDisputeMediationMapper disputeMediationMapper;
    private final HrDisputeArbitrationMapper disputeArbitrationMapper;
    private final HrLaborDisputeMapper laborDisputeMapper;
    private final HrEmployeeContractMapper employeeContractMapper;
    private final HrEmployeeDocumentMapper employeeDocumentMapper;
    private final HrCandidateMapper candidateMapper;
    private final HrRuleSupport ruleSupport;
    private final IHrAttendanceAppealService appeals;
    private final HrGrievanceAccessService grievanceAccess;

    @PostMapping("/authorize")
    @Inner(allowedServices = "cloudflow-auth")
    @SaCheckPermission("system:file:preview")
    @RepeatSubmit.Disabled
    @SysLog(value = "核验简历预览范围", logParams = false)
    public R<FilePreviewBinding> authorize(@RequestBody FilePreviewRequest request) {
        FilePreviewAccess.requireContext();
        return authorizeBinding(request);
    }

    @PostMapping("/download-authorize")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "核验简历下载范围", logParams = false)
    public R<FilePreviewBinding> authorizeDownload(@RequestBody FilePreviewRequest request) {
        FilePreviewAccess.requireSession();
        request.validated();
        Long tenantId = UserContext.getTenantId();
        if ("HR_DISPUTE_MEDIATION".equals(request.bizType())) {
            StpUtil.checkPermission("hr:dispute:mediation");
            HrDisputeMediation record = disputeMediationMapper.selectById(request.childId());
            if (record == null || !Objects.equals(tenantId, record.getTenantId())
                    || !Integer.valueOf(0).equals(record.getDeleted())
                    || !Objects.equals(request.businessId(), record.getDisputeId())) {
                throw FilePreviewReferences.denied();
            }
            assertActiveDispute(tenantId, request.businessId());
            grievanceAccess.assertDisputeAccess(request.businessId());
            return R.ok(new FilePreviewBinding(
                    FilePreviewReferences.choose(request, FilePreviewReferences.split(record.getAgreementUrl())),
                    String.valueOf(record.getUpdateTime())));
        }
        if ("HR_DISPUTE_ARBITRATION".equals(request.bizType())) {
            StpUtil.checkPermission("hr:dispute:arbitration");
            HrDisputeArbitration record = disputeArbitrationMapper.selectById(request.childId());
            if (record == null || !Objects.equals(tenantId, record.getTenantId())
                    || !Integer.valueOf(0).equals(record.getDeleted())
                    || !Objects.equals(request.businessId(), record.getDisputeId())) {
                throw FilePreviewReferences.denied();
            }
            assertActiveDispute(tenantId, request.businessId());
            grievanceAccess.assertDisputeAccess(request.businessId());
            return R.ok(new FilePreviewBinding(
                    FilePreviewReferences.choose(request, FilePreviewReferences.split(record.getAwardDocUrl())),
                    String.valueOf(record.getUpdateTime())));
        }
        if ("HR_EMPLOYEE_CONTRACT".equals(request.bizType())) {
            StpUtil.checkPermission("hr:employees:view");
            HrEmployeeContract record = employeeContractMapper.selectById(request.businessId());
            if (record == null || !Objects.equals(tenantId, record.getTenantId())
                    || !Integer.valueOf(0).equals(record.getDeleted())) {
                throw FilePreviewReferences.denied();
            }
            ruleSupport.assertEmployeeScope(record.getEmployeeId());
            List<String> references = record.getAttachmentUrls() == null ? List.of() : record.getAttachmentUrls();
            return R.ok(new FilePreviewBinding(
                    FilePreviewReferences.choose(request, references),
                    record.getVersion() + ":" + record.getUpdateTime()));
        }
        if ("HR_EMPLOYEE_DOCUMENT".equals(request.bizType())) {
            StpUtil.checkPermission("hr:employees:view");
            HrEmployeeDocument record = employeeDocumentMapper.selectById(request.businessId());
            if (record == null || !Objects.equals(tenantId, record.getTenantId())
                    || !Integer.valueOf(0).equals(record.getDeleted())) {
                throw FilePreviewReferences.denied();
            }
            ruleSupport.assertEmployeeScope(record.getEmployeeId());
            List<String> references = record.getAttachmentUrls() == null ? List.of() : record.getAttachmentUrls();
            return R.ok(new FilePreviewBinding(
                    FilePreviewReferences.choose(request, references),
                    String.valueOf(record.getUpdateTime())));
        }
        if ("HR_ATTENDANCE_APPEAL".equals(request.bizType())) {
            StpUtil.checkPermission("hr:attendance:list");
            HrAttendanceAppealVO record = appeals.getDetail(request.businessId());
            if (record == null) {
                throw FilePreviewReferences.denied();
            }
            List<String> references = new ArrayList<>();
            JsonNode evidence = record.getEvidenceUrls();
            if (evidence != null && evidence.isArray()) {
                evidence.forEach(value -> {
                    if (value.isTextual()) {
                        references.add(value.asText());
                    }
                });
            }
            return R.ok(new FilePreviewBinding(
                    FilePreviewReferences.choose(request, references),
                    String.valueOf(record.getUpdateTime())));
        }
        return authorizeBinding(request);
    }

    private void assertActiveDispute(Long tenantId, Long disputeId) {
        HrLaborDispute dispute = laborDisputeMapper.selectById(disputeId);
        if (dispute == null || !Objects.equals(tenantId, dispute.getTenantId())
                || !Integer.valueOf(0).equals(dispute.getDeleted())) {
            throw FilePreviewReferences.denied();
        }
    }

    private R<FilePreviewBinding> authorizeBinding(FilePreviewRequest request) {
        StpUtil.checkPermission("hr:recruitment:list");
        request.validated();
        if (!"HR_RESUME".equals(request.bizType())) {
            throw FilePreviewReferences.denied();
        }
        HrCandidate candidate = candidateMapper.selectById(request.businessId());
        if (candidate == null || !Objects.equals(UserContext.getTenantId(), candidate.getTenantId())
                || !Integer.valueOf(0).equals(candidate.getDeleted())) {
            throw FilePreviewReferences.denied();
        }
        List<String> references = candidate.getResumeAttachmentUrls() == null
                ? List.of() : candidate.getResumeAttachmentUrls();
        String reference = FilePreviewReferences.choose(request, references);
        return R.ok(new FilePreviewBinding(reference, candidate.getVersion() + ":" + candidate.getUpdateTime()));
    }
}
