package com.cloudflow.hr.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.tenant.TenantBroker;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.common.workflow.callback.service.WorkflowCallbackService;
import com.cloudflow.hr.domain.entity.HrAttendanceAppeal;
import com.cloudflow.hr.domain.entity.HrBenefitRequest;
import com.cloudflow.hr.domain.entity.HrCertificateRequest;
import com.cloudflow.hr.domain.entity.HrCompChange;
import com.cloudflow.hr.domain.entity.HrContractSignature;
import com.cloudflow.hr.domain.entity.HrLaborDispute;
import com.cloudflow.hr.domain.entity.HrLifecycleApplication;
import com.cloudflow.hr.domain.entity.HrMallOrder;
import com.cloudflow.hr.domain.entity.HrOffer;
import com.cloudflow.hr.domain.entity.HrPayrollBatch;
import com.cloudflow.hr.domain.entity.HrPayrollCorrection;
import com.cloudflow.hr.domain.entity.HrPerformanceObjective;
import com.cloudflow.hr.domain.entity.HrRecruitmentRequisition;
import com.cloudflow.hr.domain.entity.HrTalentReview;
import com.cloudflow.hr.domain.entity.HrTalentReviewParticipant;
import com.cloudflow.hr.domain.entity.HrTalentSuccessionPlan;
import com.cloudflow.hr.domain.entity.HrTalentSuccessor;
import com.cloudflow.hr.domain.entity.HrTimeRequest;
import com.cloudflow.hr.domain.entity.HrTrainingEnrollment;
import com.cloudflow.hr.domain.entity.HrWorkInjury;
import com.cloudflow.hr.domain.entity.WfCallbackSideEffect;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrAttendanceAppealMapper;
import com.cloudflow.hr.mapper.HrBenefitRequestMapper;
import com.cloudflow.hr.mapper.HrLifecycleApplicationMapper;
import com.cloudflow.hr.mapper.HrTalentReviewMapper;
import com.cloudflow.hr.mapper.HrTalentReviewParticipantMapper;
import com.cloudflow.hr.mapper.HrTalentSuccessionPlanMapper;
import com.cloudflow.hr.mapper.HrTalentSuccessorMapper;
import com.cloudflow.hr.mapper.HrTrainingEnrollmentMapper;
import com.cloudflow.hr.mapper.HrTrainingSessionMapper;
import com.cloudflow.hr.mapper.HrWorkInjuryMapper;
import com.cloudflow.hr.mapper.WfCallbackSideEffectMapper;
import com.cloudflow.hr.service.HrAdvanceApplicationService;
import com.cloudflow.hr.service.HrAttendanceBusinessService;
import com.cloudflow.hr.service.HrEmployeeOnboardingService;
import com.cloudflow.hr.service.HrHSupport;
import com.cloudflow.hr.service.HrLeaveBusinessService;
import com.cloudflow.hr.service.HrMessageService;
import com.cloudflow.hr.service.HrOvertimeService;
import com.cloudflow.hr.service.HrPayrollBatchService;
import com.cloudflow.hr.service.HrPayrollCorrectionService;
import com.cloudflow.hr.service.HrRecruitmentApprovalService;
import com.cloudflow.hr.service.HrRecruitmentService;
import com.cloudflow.hr.service.HrReferralBonusService;
import com.cloudflow.hr.service.HrRuleSupport;
import com.cloudflow.hr.service.HrSettlementWorkflowService;
import com.cloudflow.hr.service.HrShiftRequestService;
import com.cloudflow.hr.service.HrWorkflowBridgeService;
import com.cloudflow.hr.service.IHrCertificateService;
import com.cloudflow.hr.service.IHrContractSignatureService;
import com.cloudflow.hr.service.IHrMallOrderService;
import com.cloudflow.hr.service.IHrTalentPoolService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * HR 工作流审批回调实现。
 * 统一经由 {@link HrWorkflowBridgeService} 的 XML 绑定更新业务状态，
 * 并通过 {@code wf_callback_side_effect} 幂等表触发下游领域副作用。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HrWorkflowCallbackServiceImpl implements WorkflowCallbackService {

    private static final Set<String> CALLBACK_APPROVING_STATUSES = Set.of(
            "SUBMITTED", "PENDING", "PENDING_APPROVAL", "APPROVING", "IN_PROGRESS", "APPLYING");
    private static final Set<String> CONTRACT_SIGN_APPROVING_STATUSES = Set.of("PENDING", "SIGNING");

    private final HrWorkflowBridgeService workflowBridgeService;
    private final HrEmployeeOnboardingService employeeOnboardingService;
    private final HrRecruitmentService recruitmentService;
    private final HrLifecycleApplicationMapper lifecycleApplicationMapper;
    private final HrAttendanceAppealMapper attendanceAppealMapper;
    private final HrTrainingEnrollmentMapper trainingEnrollmentMapper;
    private final HrTrainingSessionMapper trainingSessionMapper;
    private final IHrCertificateService certificateService;
    private final IHrContractSignatureService contractSignatureService;
    private final HrTalentReviewMapper talentReviewMapper;
    private final HrTalentReviewParticipantMapper talentReviewParticipantMapper;
    private final HrTalentSuccessionPlanMapper talentSuccessionPlanMapper;
    private final HrTalentSuccessorMapper talentSuccessorMapper;
    private final IHrTalentPoolService talentPoolService;
    private final HrMessageService messageService;
    private final HrBenefitRequestMapper benefitRequestMapper;
    private final IHrMallOrderService mallOrderService;
    private final HrWorkInjuryMapper workInjuryMapper;
    private final WfCallbackSideEffectMapper callbackSideEffectMapper;
    private final HrLeaveBusinessService leaveBusinessService;
    private final HrPayrollBatchService payrollBatchService;
    private final HrPayrollCorrectionService payrollCorrectionService;
    private final HrAttendanceBusinessService attendanceBusinessService;
    private final HrRuleSupport ruleSupport;
    private final HrOvertimeService overtimeService;
    private final HrShiftRequestService shiftRequestService;
    private final HrReferralBonusService referralBonus;
    private final HrRecruitmentApprovalService recruitmentApproval;
    private final HrAdvanceApplicationService advanceApplications;
    private final HrSettlementWorkflowService settlementWorkflow;

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void handleApprovalResult(ApprovalResultDTO dto) {
        validateApprovalResult(dto);
        log.info("收到审批结果回调，businessType: {}, businessId: {}, result: {}, processInstanceId: {}",
                dto.getBusinessType(), dto.getBusinessId(), dto.getApprovalResult(), dto.getProcessInstanceId());

        TenantBroker.runAs(dto.getTenantId(), tid -> {
            Long previousTenantId = UserContext.getTenantId();
            UserContext.setTenantId(tid);
            try {
                ApprovalResultDTO normalizedDto = normalizeForSubService(dto);
                if ("HR_OVERTIME".equals(dto.getBusinessType())) {
                    HrHSupport.runAsTenant(tid, () -> overtimeService.onApproval(normalizedDto));
                    return;
                }
                if ("HR_SHIFT_REQUEST".equals(dto.getBusinessType())) {
                    HrHSupport.runAsTenant(tid, () -> shiftRequestService.onApproval(normalizedDto));
                    return;
                }
                if ("HR_REFERRAL".equals(dto.getBusinessType())) {
                    HrHSupport.runAsTenant(tid, () -> referralBonus.onApproval(normalizedDto));
                    return;
                }
                if ("HR_ADVANCE".equals(dto.getBusinessType())) {
                    HrHSupport.runAsTenant(tid, () -> advanceApplications.onApproval(normalizedDto));
                    return;
                }
                if ("HR_SETTLEMENT".equals(dto.getBusinessType())) {
                    HrHSupport.runAsTenant(tid, () -> settlementWorkflow.onApproval(normalizedDto));
                    return;
                }
                if ("HR_PAYROLL_CORRECTION".equals(dto.getBusinessType())) {
                    AtomicBoolean handled = new AtomicBoolean();
                    HrHSupport.runAsTenant(tid, () -> handled.set(
                            payrollCorrectionService.handleOvertimeApproval(normalizedDto)
                                    || payrollCorrectionService.handleAdvanceApproval(normalizedDto)));
                    if (handled.get()) {
                        return;
                    }
                }
                String canonicalType = "HR_OFFER".equals(dto.getBusinessType()) ? "OFFER" : dto.getBusinessType();
                CallbackTarget target = resolveTarget(canonicalType);
                if ("OFFER".equals(canonicalType) && !WorkflowCallbackConstants.isClosedWithoutApproval(dto.getApprovalResult())) {
                    recruitmentApproval.verifyResult(normalizedDto);
                }
                String status = resolveStatus(canonicalType, dto.getApprovalResult());
                Runnable action = () -> applyCallbackResult(dto, target, status);
                if (target.entityClass() == HrTimeRequest.class) {
                    leaveBusinessService.withRequestLock(dto.getBusinessId(), action);
                } else if (target.entityClass() == HrPayrollCorrection.class) {
                    payrollCorrectionService.withCorrectionLock(dto.getBusinessId(), action);
                } else if (target.entityClass() == HrAttendanceAppeal.class) {
                    HrAttendanceAppeal appeal = attendanceAppealMapper.selectById(dto.getBusinessId());
                    if (appeal == null || appeal.getAttendanceDate() == null) {
                        log.warn("考勤申诉记录不存在或缺少考勤日期，跳过回调: businessId={}", dto.getBusinessId());
                        return;
                    }
                    String month = YearMonth.from(appeal.getAttendanceDate()).toString();
                    ruleSupport.locked("attendance:" + appeal.getEmployeeId() + ":" + month, () -> {
                        action.run();
                        return null;
                    });
                } else {
                    action.run();
                }
            } catch (Exception e) {
                log.error("处理审批结果失败，businessType: {}, businessId: {}",
                        dto.getBusinessType(), dto.getBusinessId(), e);
                throw e;
            } finally {
                UserContext.setTenantId(previousTenantId);
            }
        });
    }

    private void applyCallbackResult(ApprovalResultDTO dto, CallbackTarget target, String status) {
        boolean updated = workflowBridgeService.updateStatusByCallback(
                dto.getTenantId(),
                dto.getBusinessType(),
                dto.getBusinessId(),
                dto.getProcessInstanceId(),
                allowedCurrentStatuses(target),
                status,
                WorkflowCallbackConstants.WORKFLOW_UPDATE_BY);
        if (!updated) {
            log.warn("HR审批回调未命中当前流程实例或已处理，跳过副作用: businessType={}, businessId={}, instanceId={}",
                    dto.getBusinessType(), dto.getBusinessId(), dto.getProcessInstanceId());
            return;
        }
        applySideEffects(dto, target, status);
        log.info("审批回调已写入HR，businessType={}, businessId={}, status={}",
                dto.getBusinessType(), dto.getBusinessId(), status);
    }

    private Set<String> allowedCurrentStatuses(CallbackTarget target) {
        if (target != null && target.entityClass() == HrPerformanceObjective.class) {
            return Set.of("planProcessInstanceId".equals(target.instanceField()) ? "PLAN_APPROVING" : "RESULT_APPROVING");
        }
        if (target != null && target.entityClass() == HrTalentSuccessionPlan.class) {
            return Set.of("IN_PROGRESS");
        }
        if (target != null && target.entityClass() == HrWorkInjury.class) {
            return Set.of("DETERMINING");
        }
        if (target != null && target.entityClass() == HrContractSignature.class) {
            return CONTRACT_SIGN_APPROVING_STATUSES;
        }
        return CALLBACK_APPROVING_STATUSES;
    }

    private CallbackTarget resolveTarget(String businessType) {
        return switch (businessType) {
            case "HR_RECRUITMENT" -> new CallbackTarget(HrRecruitmentRequisition.class, "status", "processInstanceId");
            case "OFFER" -> new CallbackTarget(HrOffer.class, "status", "processInstanceId");
            case "HR_LIFECYCLE" -> new CallbackTarget(HrLifecycleApplication.class, "status", "processInstanceId");
            case "HR_TIME_REQUEST" -> new CallbackTarget(HrTimeRequest.class, "status", "processInstanceId");
            case "HR_COMP_CHANGE" -> new CallbackTarget(HrCompChange.class, "status", "processInstanceId");
            case "HR_PERFORMANCE_PLAN" ->
                    new CallbackTarget(HrPerformanceObjective.class, "status", "planProcessInstanceId");
            case "HR_PERFORMANCE_RESULT" ->
                    new CallbackTarget(HrPerformanceObjective.class, "status", "resultProcessInstanceId");
            case "HR_CERTIFICATE_REQUEST" -> new CallbackTarget(HrCertificateRequest.class, "status", "processInstanceId");
            case "HR_CONTRACT_SIGN" -> new CallbackTarget(HrContractSignature.class, "signStatus", "processInstanceId");
            case "HR_TRAINING_ENROLLMENT" -> new CallbackTarget(HrTrainingEnrollment.class, "status", "processInstanceId");
            case "HR_TALENT_REVIEW" -> new CallbackTarget(HrTalentReview.class, "status", "processInstanceId");
            case "HR_TALENT_SUCCESSION" -> new CallbackTarget(HrTalentSuccessionPlan.class, "status", "processInstanceId");
            case "HR_BENEFIT_REQUEST" -> new CallbackTarget(HrBenefitRequest.class, "status", "processInstanceId");
            case "HR_MALL_ORDER" -> new CallbackTarget(HrMallOrder.class, "status", "processInstanceId");
            case "HR_WORK_INJURY" -> new CallbackTarget(HrWorkInjury.class, "status", "processInstanceId");
            case "HR_LABOR_DISPUTE" -> new CallbackTarget(HrLaborDispute.class, "status", "processInstanceId");
            case "HR_ATTENDANCE_APPEAL" -> new CallbackTarget(HrAttendanceAppeal.class, "status", "instanceId");
            case "HR_PAYROLL_CORRECTION" -> new CallbackTarget(HrPayrollCorrection.class, "status", "instanceId");
            case "HR_PAYROLL_BATCH" -> new CallbackTarget(HrPayrollBatch.class, "status", "instanceId");
            default -> throw new HrBusinessException("UNSUPPORTED_BUSINESS_TYPE",
                    "不支持的业务类型：" + businessType);
        };
    }

    private String resolveStatus(String businessType, String approvalResult) {
        if (WorkflowCallbackConstants.isClosedWithoutApproval(approvalResult)) {
            return "CANCELLED";
        }
        if (WorkflowCallbackConstants.RESULT_REJECTED.equals(approvalResult)) {
            return "REJECTED";
        }
        if ("HR_RECRUITMENT".equals(businessType)) {
            return "RECRUITING";
        }
        if ("HR_PERFORMANCE_PLAN".equals(businessType)) {
            return "PLAN_APPROVED";
        }
        if ("HR_PERFORMANCE_RESULT".equals(businessType)) {
            return "COMPLETED";
        }
        if ("HR_CONTRACT_SIGN".equals(businessType)) {
            return "SIGNED";
        }
        if ("HR_TALENT_REVIEW".equals(businessType) || "HR_TALENT_SUCCESSION".equals(businessType)) {
            return "PUBLISHED";
        }
        if ("HR_WORK_INJURY".equals(businessType)) {
            return "DETERMINED";
        }
        if ("HR_LABOR_DISPUTE".equals(businessType)) {
            return "AWARDED";
        }
        if ("HR_PAYROLL_BATCH".equals(businessType)) {
            return "SUBMITTED";
        }
        return "APPROVED";
    }

    private void applySideEffects(ApprovalResultDTO dto, CallbackTarget target, String status) {
        if (target.entityClass() == HrPayrollCorrection.class) {
            runSideEffectOnce(dto, "PAYROLL_CORRECTION_" + status,
                    () -> payrollCorrectionService.onApproval(dto.getBusinessId(), status));
            return;
        }
        if (target.entityClass() == HrPayrollBatch.class) {
            runSideEffectOnce(dto, "PAYROLL_BATCH_" + status,
                    () -> payrollBatchService.onWorkflowCallback(dto.getBusinessId(), status));
            return;
        }
        if (target.entityClass() == HrAttendanceAppeal.class && "APPROVED".equals(status)) {
            runSideEffectOnce(dto, "ATTENDANCE_APPEAL_ADJUST", () -> {
                HrAttendanceAppeal appeal = attendanceAppealMapper.selectById(dto.getBusinessId());
                if (appeal != null) {
                    attendanceBusinessService.applyAppeal(appeal);
                }
            });
            return;
        }
        if (target.entityClass() == HrTimeRequest.class
                && ("APPROVED".equals(status) || "REJECTED".equals(status) || "CANCELLED".equals(status))) {
            String quotaAction = "CANCELLED".equals(status) ? "REJECTED" : status;
            runSideEffectOnce(dto, "LEAVE_QUOTA_" + status,
                    () -> leaveBusinessService.onApproval(dto.getBusinessId(), quotaAction));
            return;
        }
        if (target.entityClass() == HrLifecycleApplication.class && "APPROVED".equals(status)) {
            HrLifecycleApplication application = lifecycleApplicationMapper.selectById(dto.getBusinessId());
            if (application != null && "ONBOARDING".equalsIgnoreCase(application.getType())) {
                runSideEffectOnce(dto, "ONBOARDING_CREATE_EMPLOYEE",
                        () -> employeeOnboardingService.createEmployeeFromApprovedApplication(dto.getBusinessId()));
            }
            return;
        }
        if (target.entityClass() == HrTrainingEnrollment.class) {
            if (!"APPROVED".equals(status)) {
                return;
            }
            HrTrainingEnrollment enrollment = trainingEnrollmentMapper.selectById(dto.getBusinessId());
            if (enrollment == null || enrollment.getSessionId() == null) {
                return;
            }
            runSideEffectOnce(dto, "TRAINING_ENROLLED_COUNT",
                    () -> trainingSessionMapper.incrementEnrolledCount(enrollment.getSessionId(), dto.getTenantId()));
            return;
        }
        if (target.entityClass() == HrCertificateRequest.class && "APPROVED".equals(status)) {
            runSideEffectOnce(dto, "CERTIFICATE_ISSUE_PDF",
                    () -> certificateService.issuePdf(dto.getBusinessId()));
            return;
        }
        if (target.entityClass() == HrOffer.class && "APPROVED".equals(status)) {
            // 唯一入职管道：Offer 审批通过后仅幂等转入待入职生命周期申请，禁止旁路直接创建 sys_user 与 hr_employee。
            runSideEffectOnce(dto, "OFFER_CONVERT_ONBOARDING", () -> {
                Long applicationId = recruitmentService.convertOfferToOnboarding(dto.getBusinessId());
                log.info("Offer 审批通过，已幂等转入待入职生命周期申请: offerId={}, applicationId={}",
                        dto.getBusinessId(), applicationId);
            });
            return;
        }
        if (target.entityClass() == HrContractSignature.class) {
            if ("SIGNED".equals(status)) {
                runSideEffectOnce(dto, "CONTRACT_SIGNED",
                        () -> contractSignatureService.onSigned(dto.getBusinessId()));
            } else {
                runSideEffectOnce(dto, "CONTRACT_SYNC_" + status,
                        () -> contractSignatureService.syncContractSignStatus(dto.getBusinessId(), status));
            }
            return;
        }
        if (target.entityClass() == HrTalentReview.class && "PUBLISHED".equals(status)) {
            runSideEffectOnce(dto, "TALENT_REVIEW_PUBLISH", () -> {
                Long reviewId = dto.getBusinessId();
                Long tenantId = dto.getTenantId();
                LocalDateTime now = LocalDateTime.now();
                talentReviewMapper.markPublishedAt(tenantId, reviewId, now, now);
                List<HrTalentReviewParticipant> hiPos = talentReviewParticipantMapper
                        .selectHiPosByReview(tenantId, reviewId);
                for (HrTalentReviewParticipant participant : hiPos) {
                    talentPoolService.joinDefaultHipoPool(tenantId, participant.getEmployeeId(), reviewId);
                }
                log.info("人才盘点发布回调完成，reviewId={}, 入 HiPo 池人数={}", reviewId, hiPos.size());
            });
            return;
        }
        if (target.entityClass() == HrTalentSuccessionPlan.class && "PUBLISHED".equals(status)) {
            runSideEffectOnce(dto, "TALENT_SUCCESSION_NOTIFY", () -> {
                Long planId = dto.getBusinessId();
                Long tenantId = dto.getTenantId();
                LocalDateTime now = LocalDateTime.now();
                talentSuccessionPlanMapper.markPublishedAt(tenantId, planId, now, now);
                List<HrTalentSuccessor> successors = talentSuccessorMapper.selectActiveByPlan(tenantId, planId);
                for (HrTalentSuccessor successor : successors) {
                    messageService.sendToEmployee(tenantId, successor.getEmployeeId(), "BIZ_REMINDER",
                            "您已被提名为关键岗位继任人",
                            "继任计划已发布，请关注后续发展路径与培养计划。",
                            "/hr/performance-talent?tab=talent", "HR_TALENT_SUCCESSION", planId);
                }
                log.info("继任计划发布回调完成，planId={}, 通知继任人数={}", planId, successors.size());
            });
            return;
        }
        if (target.entityClass() == HrBenefitRequest.class && "APPROVED".equals(status)) {
            runSideEffectOnce(dto, "BENEFIT_PAID_AT", () -> {
                LocalDateTime now = LocalDateTime.now();
                benefitRequestMapper.markPaidAt(dto.getTenantId(), dto.getBusinessId(), now, now);
            });
            return;
        }
        if (target.entityClass() == HrMallOrder.class && ("REJECTED".equals(status) || "CANCELLED".equals(status))) {
            String cancelMsg = "CANCELLED".equals(status) ? "工作流撤回或终止" : "工作流驳回";
            runSideEffectOnce(dto, "MALL_ORDER_CANCEL",
                    () -> mallOrderService.cancel(dto.getBusinessId(), cancelMsg));
            return;
        }
        if (target.entityClass() == HrWorkInjury.class && "DETERMINED".equals(status)) {
            runSideEffectOnce(dto, "WORK_INJURY_NOTIFY", () -> {
                Long injuryId = dto.getBusinessId();
                Long tenantId = dto.getTenantId();
                LocalDateTime now = LocalDateTime.now();
                workInjuryMapper.markDeterminedAt(tenantId, injuryId, now, now);
                HrWorkInjury injury = workInjuryMapper.selectById(injuryId);
                if (injury != null && injury.getEmployeeId() != null) {
                    messageService.sendToEmployee(tenantId, injury.getEmployeeId(), "BIZ_REMINDER",
                            "工伤认定结果通知",
                            "您的工伤认定已审批通过，伤残等级："
                                    + (injury.getDeterminedGrade() == null ? "待定" : injury.getDeterminedGrade()),
                            "/hr/relations?tab=work-injuries", "HR_WORK_INJURY", injuryId);
                }
                log.info("工伤认定回调完成，injuryId={}", injuryId);
            });
        }
    }

    private void runSideEffectOnce(ApprovalResultDTO dto, String effectKey, Runnable action) {
        WfCallbackSideEffect marker = new WfCallbackSideEffect();
        marker.setTenantId(dto.getTenantId());
        marker.setBusinessType(dto.getBusinessType());
        marker.setBusinessId(dto.getBusinessId());
        marker.setProcessInstanceId(dto.getProcessInstanceId());
        marker.setEffectKey(effectKey);
        marker.setCreateTime(LocalDateTime.now());
        try {
            callbackSideEffectMapper.insert(marker);
        } catch (DuplicateKeyException e) {
            log.info("工作流回调副作用已执行，跳过重复执行: businessType={}, businessId={}, effectKey={}",
                    dto.getBusinessType(), dto.getBusinessId(), effectKey);
            return;
        }
        action.run();
    }

    private void validateApprovalResult(ApprovalResultDTO dto) {
        if (dto == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "审批结果 DTO 不能为空");
        }
        if (dto.getTenantId() == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "租户 ID 不能为空");
        }
        if (dto.getProcessInstanceId() == null || dto.getProcessInstanceId().isBlank()) {
            throw new HrBusinessException("INVALID_PARAMETER", "流程实例 ID 不能为空");
        }
        if (dto.getBusinessType() == null || dto.getBusinessType().isBlank()) {
            throw new HrBusinessException("INVALID_PARAMETER", "业务类型不能为空");
        }
        if (dto.getBusinessId() == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "业务 ID 不能为空");
        }
        if (dto.getApprovalResult() == null || dto.getApprovalResult().isEmpty()) {
            throw new HrBusinessException("INVALID_PARAMETER", "审批结果不能为空");
        }
        if (!WorkflowCallbackConstants.isSupportedResult(dto.getApprovalResult())) {
            throw new HrBusinessException("INVALID_PARAMETER",
                    "不支持的审批终态结果，当前值：" + dto.getApprovalResult());
        }
    }

    private ApprovalResultDTO normalizeForSubService(ApprovalResultDTO source) {
        String raw = source.getApprovalResult();
        if (WorkflowCallbackConstants.RESULT_APPROVED.equals(raw) || WorkflowCallbackConstants.RESULT_REJECTED.equals(raw)) {
            return source;
        }
        ApprovalResultDTO copy = new ApprovalResultDTO();
        copy.setEventId(source.getEventId());
        copy.setTenantId(source.getTenantId());
        copy.setProcessInstanceId(source.getProcessInstanceId());
        copy.setBusinessType(source.getBusinessType());
        copy.setBusinessId(source.getBusinessId());
        copy.setBusinessNo(source.getBusinessNo());
        copy.setApprovalResult(WorkflowCallbackConstants.isPositive(raw)
                ? WorkflowCallbackConstants.RESULT_APPROVED
                : WorkflowCallbackConstants.RESULT_REJECTED);
        copy.setApprovalComment(source.getApprovalComment() != null ? source.getApprovalComment() : source.getTerminalReason());
        copy.setTerminalReason(source.getTerminalReason());
        copy.setApproverId(source.getApproverId());
        copy.setApproverName(source.getApproverName());
        copy.setApprovalTime(source.getApprovalTime());
        copy.setVariables(source.getVariables());
        copy.setCallbackContext(source.getCallbackContext());
        return copy;
    }

    private record CallbackTarget(Class<?> entityClass, String statusField, String instanceField) {
    }
}
