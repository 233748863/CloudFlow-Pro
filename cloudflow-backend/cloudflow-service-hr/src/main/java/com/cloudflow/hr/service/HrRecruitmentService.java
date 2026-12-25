package com.cloudflow.hr.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.redis.config.RuntimeSysConfigService;
import com.cloudflow.hr.domain.dto.HrCandidatePayload;
import com.cloudflow.hr.domain.dto.HrInterviewPayload;
import com.cloudflow.hr.domain.dto.HrLifecycleApplicationPayload;
import com.cloudflow.hr.domain.dto.HrOfferPayload;
import com.cloudflow.hr.domain.dto.HrRecruitmentChannelPayload;
import com.cloudflow.hr.domain.dto.HrRecruitmentRequisitionPayload;
import com.cloudflow.hr.domain.dto.recruitment.HrRecruitmentCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrCandidate;
import com.cloudflow.hr.domain.entity.HrInterview;
import com.cloudflow.hr.domain.entity.HrOffer;
import com.cloudflow.hr.domain.entity.HrPosition;
import com.cloudflow.hr.domain.entity.HrRecruitmentChannel;
import com.cloudflow.hr.domain.entity.HrRecruitmentRequisition;
import com.cloudflow.hr.domain.vo.recruitment.HrCandidateVO;
import com.cloudflow.hr.domain.vo.recruitment.HrInterviewVO;
import com.cloudflow.hr.domain.vo.recruitment.HrOfferVO;
import com.cloudflow.hr.domain.vo.recruitment.HrRecruitmentChannelVO;
import com.cloudflow.hr.domain.vo.recruitment.HrRecruitmentRequisitionVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrCandidateMapper;
import com.cloudflow.hr.mapper.HrInterviewMapper;
import com.cloudflow.hr.mapper.HrOfferMapper;
import com.cloudflow.hr.mapper.HrPositionMapper;
import com.cloudflow.hr.mapper.HrRecruitmentChannelMapper;
import com.cloudflow.hr.mapper.HrRecruitmentRequisitionMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class HrRecruitmentService {

    private final HrRecruitmentRequisitionMapper requisitionMapper;
    private final HrCandidateMapper candidateMapper;
    private final HrInterviewMapper interviewMapper;
    private final HrOfferMapper offerMapper;
    private final HrRecruitmentChannelMapper channelMapper;
    private final HrPositionMapper positionMapper;
    private final HrOrgDirectoryService orgDirectoryService;
    private final HrDomainGuardService guardService;
    private final HrWorkflowBridgeService workflowBridgeService;
    private final RuntimeSysConfigService runtimeSysConfigService;
    private final HrRecruitmentIdentityService recruitmentIdentities;
    private final HrReferralProgressService referralProgress;
    private final HrLifecycleService lifecycleService;
    private final HrViewSupport viewSupport;
    private final ObjectMapper objectMapper;

    public PageResult<HrRecruitmentRequisitionVO> pageRequisitions(HrRecruitmentCommonQueryDTO query) {
        long tenantId = guardService.currentTenantId();
        long pageNum = query != null && query.getPageNum() != null ? query.getPageNum() : 1L;
        long pageSize = query != null && query.getPageSize() != null ? query.getPageSize() : 20L;
        Page<HrRecruitmentRequisition> page = requisitionMapper.selectPageByCondition(
                new Page<>(pageNum, pageSize), tenantId, query);
        return PageResult.of(enrichRequisitions(tenantId, page.getRecords()),
                page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createRequisition(HrRecruitmentRequisitionPayload payload) {
        if (payload == null || !StringUtils.hasText(payload.getTitle())) {
            throw new HrBusinessException("INVALID_PARAMETER", "招聘需求标题不能为空");
        }
        long tenantId = guardService.currentTenantId();
        HrRecruitmentRequisition entity = new HrRecruitmentRequisition();
        entity.setTenantId(tenantId);
        entity.setRequisitionNo(StringUtils.hasText(payload.getRequisitionNo())
                ? payload.getRequisitionNo().trim() : viewSupport.nextNo("REQ"));
        entity.setTitle(payload.getTitle().trim());
        entity.setDeptId(payload.getDeptId());
        entity.setPositionId(payload.getPositionId());
        entity.setHeadcount(payload.getHeadcount() == null ? 1 : payload.getHeadcount());
        entity.setHiredCount(0);
        entity.setSalaryMin(payload.getSalaryMin());
        entity.setSalaryMax(payload.getSalaryMax());
        entity.setExpectedArrivalDate(payload.getExpectedArrivalDate());
        entity.setReason(payload.getReason());
        entity.setRequirements(payload.getRequirements());
        entity.setStatus("DRAFT");
        entity.setDeleted(0);
        entity.setVersion(0);
        String operator = guardService.currentUserName();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        requisitionMapper.insert(entity);
        guardService.writeAuditLog("hr_recruitment_requisition", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateRequisition(Long id, HrRecruitmentRequisitionPayload payload) {
        long tenantId = guardService.currentTenantId();
        HrRecruitmentRequisition existing = requireRequisition(tenantId, id);
        if (!Set.of("DRAFT", "REJECTED", "RECRUITING").contains(existing.getStatus())) {
            throw new HrBusinessException("INVALID_STATUS", "当前招聘需求状态不允许编辑");
        }
        HrRecruitmentRequisition before = objectMapper.convertValue(existing, HrRecruitmentRequisition.class);
        if (payload.getTitle() != null) {
            existing.setTitle(payload.getTitle().trim());
        }
        if (payload.getDeptId() != null) {
            existing.setDeptId(payload.getDeptId());
        }
        if (payload.getPositionId() != null) {
            existing.setPositionId(payload.getPositionId());
        }
        if (payload.getHeadcount() != null) {
            existing.setHeadcount(payload.getHeadcount());
        }
        if (payload.getSalaryMin() != null) {
            existing.setSalaryMin(payload.getSalaryMin());
        }
        if (payload.getSalaryMax() != null) {
            existing.setSalaryMax(payload.getSalaryMax());
        }
        if (payload.getExpectedArrivalDate() != null) {
            existing.setExpectedArrivalDate(payload.getExpectedArrivalDate());
        }
        if (payload.getReason() != null) {
            existing.setReason(payload.getReason());
        }
        if (payload.getRequirements() != null) {
            existing.setRequirements(payload.getRequirements());
        }
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (requisitionMapper.updateById(existing) != 1) {
            throw new HrBusinessException("CONFLICT", "招聘需求已被并发修改，请刷新后重试");
        }
        guardService.writeAuditLog("hr_recruitment_requisition", id, "UPDATE", before, existing);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeRequisitionStatus(Long id, String action) {
        long tenantId = guardService.currentTenantId();
        HrRecruitmentRequisition req = requireRequisition(tenantId, id);
        String operation = action == null ? "" : action.trim().toLowerCase(Locale.ROOT);
        if ("approve".equals(operation) || "reject".equals(operation)) {
            throw new HrBusinessException("WORKFLOW_REQUIRED", "招聘需求审批必须经由工作流待办处理，禁止直接变更状态");
        }
        if ("submit".equals(operation)) {
            if (!Set.of("DRAFT", "REJECTED").contains(req.getStatus())) {
                throw new HrBusinessException("INVALID_STATUS", "仅草稿或已驳回的招聘需求可以提交审批");
            }
            String processKey = runtimeSysConfigService.getString(
                    "sys.hr.recruitment.processKey", "hr_recruitment_requisition");
            Map<String, Object> variables = new LinkedHashMap<>();
            variables.put("requisitionId", req.getId());
            variables.put("requisitionNo", req.getRequisitionNo());
            variables.put("title", req.getTitle());
            variables.put("deptId", req.getDeptId());
            variables.put("positionId", req.getPositionId());
            variables.put("headcount", req.getHeadcount());
            String reservationToken = workflowBridgeService.submitApproval(
                    "HR_RECRUITMENT",
                    req.getId(),
                    req.getRequisitionNo(),
                    processKey,
                    "招聘需求审批-" + req.getTitle(),
                    null,
                    variables);
            req.setStatus("APPROVING");
            req.setProcessInstanceId(reservationToken);
            req.setUpdateBy(guardService.currentUserName());
            req.setUpdateTime(LocalDateTime.now());
            requisitionMapper.updateById(req);
            guardService.writeAuditLog("hr_recruitment_requisition", id, "SUBMIT", null, req);
            return;
        }
        if ("cancel".equals(operation)) {
            String instanceId = req.getProcessInstanceId();
            req.setStatus("CANCELLED");
            req.setUpdateBy(guardService.currentUserName());
            req.setUpdateTime(LocalDateTime.now());
            requisitionMapper.updateById(req);
            if (StringUtils.hasText(instanceId)) {
                workflowBridgeService.cancelApproval("HR_RECRUITMENT", req.getId(), instanceId, "招聘需求撤回");
            }
            guardService.writeAuditLog("hr_recruitment_requisition", id, "CANCEL", null, req);
            return;
        }
        if ("complete".equals(operation) || "close".equals(operation)) {
            if (!"RECRUITING".equals(req.getStatus())) {
                throw new HrBusinessException("INVALID_STATUS", "仅招聘中的需求可以关闭完成");
            }
            req.setStatus("COMPLETED");
            req.setUpdateBy(guardService.currentUserName());
            req.setUpdateTime(LocalDateTime.now());
            requisitionMapper.updateById(req);
            guardService.writeAuditLog("hr_recruitment_requisition", id, "COMPLETE", null, req);
            return;
        }
        throw new HrBusinessException("UNSUPPORTED_ACTION", "不支持的招聘需求状态操作：" + action);
    }

    public PageResult<HrCandidateVO> pageCandidates(HrRecruitmentCommonQueryDTO query) {
        long tenantId = guardService.currentTenantId();
        long pageNum = query != null && query.getPageNum() != null ? query.getPageNum() : 1L;
        long pageSize = query != null && query.getPageSize() != null ? query.getPageSize() : 20L;
        Page<HrCandidate> page = candidateMapper.selectPageByCondition(
                new Page<>(pageNum, pageSize), tenantId, query);
        return PageResult.of(enrichCandidates(tenantId, page.getRecords()),
                page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createCandidate(HrCandidatePayload payload) {
        if (payload == null || !StringUtils.hasText(payload.getName())) {
            throw new HrBusinessException("INVALID_PARAMETER", "候选人姓名不能为空");
        }
        long tenantId = guardService.currentTenantId();
        HrCandidate entity = new HrCandidate();
        entity.setTenantId(tenantId);
        entity.setCandidateNo(StringUtils.hasText(payload.getCandidateNo())
                ? payload.getCandidateNo().trim() : viewSupport.nextNo("CAN"));
        entity.setRequisitionId(payload.getRequisitionId());
        entity.setName(payload.getName().trim());
        entity.setGender(payload.getGender());
        entity.setPhone(payload.getPhone());
        entity.setEmail(payload.getEmail());
        entity.setSource(StringUtils.hasText(payload.getSource()) ? payload.getSource() : "DIRECT");
        entity.setChannelId(payload.getChannelId());
        entity.setStatus(StringUtils.hasText(payload.getStatus()) ? payload.getStatus() : "NEW");
        entity.setRejectReason(payload.getRejectReason());
        entity.setResumeAttachmentUrls(payload.getResumeAttachmentUrls());
        entity.setDeleted(0);
        entity.setVersion(0);
        String operator = guardService.currentUserName();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);

        recruitmentIdentities.prepareCandidate(entity);
        referralProgress.verifyCandidateWrite(entity, null);
        candidateMapper.insert(entity);
        recruitmentIdentities.occupyCandidate(entity);
        referralProgress.recruitmentChanged(entity);
        guardService.writeAuditLog("hr_candidate", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateCandidate(Long id, HrCandidatePayload payload) {
        long tenantId = guardService.currentTenantId();
        HrCandidate existing = candidateMapper.lockCandidate(tenantId, id);
        if (existing == null) {
            throw new HrBusinessException("CANDIDATE_NOT_FOUND", "候选人不存在：" + id);
        }
        HrCandidate before = objectMapper.convertValue(existing, HrCandidate.class);
        if (payload.getRequisitionId() != null) {
            existing.setRequisitionId(payload.getRequisitionId());
        }
        if (payload.getName() != null) {
            existing.setName(payload.getName().trim());
        }
        if (payload.getGender() != null) {
            existing.setGender(payload.getGender());
        }
        if (payload.getPhone() != null) {
            existing.setPhone(payload.getPhone());
        }
        if (payload.getEmail() != null) {
            existing.setEmail(payload.getEmail());
        }
        if (payload.getSource() != null) {
            existing.setSource(payload.getSource());
        }
        if (payload.getChannelId() != null) {
            existing.setChannelId(payload.getChannelId());
        }
        if (payload.getStatus() != null) {
            existing.setStatus(payload.getStatus());
        }
        if (payload.getRejectReason() != null) {
            existing.setRejectReason(payload.getRejectReason());
        }
        if (payload.getResumeAttachmentUrls() != null) {
            existing.setResumeAttachmentUrls(payload.getResumeAttachmentUrls());
        }
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());

        recruitmentIdentities.prepareCandidate(existing);
        referralProgress.verifyCandidateWrite(existing, before);
        if (candidateMapper.updateById(existing) != 1) {
            throw new HrBusinessException("CONFLICT", "候选人信息已被并发修改，请刷新后重试");
        }
        recruitmentIdentities.occupyCandidateHistory(existing, before);
        referralProgress.recruitmentChanged(existing);
        guardService.writeAuditLog("hr_candidate", id, "UPDATE", before, existing);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateCandidateStatus(Long id, String status, String rejectReason) {
        long tenantId = guardService.currentTenantId();
        HrCandidate existing = candidateMapper.lockCandidate(tenantId, id);
        if (existing == null) {
            throw new HrBusinessException("CANDIDATE_NOT_FOUND", "候选人不存在：" + id);
        }
        HrCandidate before = objectMapper.convertValue(existing, HrCandidate.class);
        existing.setStatus(status);
        existing.setRejectReason(rejectReason == null ? "" : rejectReason);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());

        referralProgress.verifyCandidateWrite(existing, before);
        if (candidateMapper.updateById(existing) != 1) {
            throw new HrBusinessException("CONFLICT", "候选人状态已被并发修改，请刷新后重试");
        }
        referralProgress.recruitmentChanged(existing);
        guardService.writeAuditLog("hr_candidate", id, "UPDATE_STATUS", before, existing);
    }

    public List<HrInterviewVO> listInterviews(HrRecruitmentCommonQueryDTO query) {
        long tenantId = guardService.currentTenantId();
        List<HrInterview> rows = interviewMapper.selectListByCondition(tenantId, query);
        return enrichInterviews(tenantId, rows);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createInterview(HrInterviewPayload payload) {
        if (payload == null || payload.getCandidateId() == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "候选人不能为空");
        }
        long tenantId = guardService.currentTenantId();
        recruitmentIdentities.requireCandidate(payload.getCandidateId());
        HrInterview entity = new HrInterview();
        entity.setTenantId(tenantId);
        entity.setCandidateId(payload.getCandidateId());
        entity.setInterviewRound(StringUtils.hasText(payload.getInterviewRound()) ? payload.getInterviewRound() : "FIRST");
        entity.setInterviewType(StringUtils.hasText(payload.getInterviewType()) ? payload.getInterviewType() : "ONSITE");
        entity.setInterviewTime(payload.getInterviewTime());
        entity.setInterviewEndTime(payload.getInterviewEndTime());
        entity.setInterviewerIds(payload.getInterviewerIds());
        entity.setInterviewerNames(payload.getInterviewerNames());
        entity.setLocation(payload.getLocation());
        entity.setEvaluation(payload.getEvaluation());
        entity.setScore(payload.getScore());
        entity.setResult(payload.getResult());
        entity.setStatus(StringUtils.hasText(payload.getStatus()) ? payload.getStatus() : "SCHEDULED");
        entity.setDeleted(0);
        entity.setVersion(0);
        String operator = guardService.currentUserName();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        interviewMapper.insert(entity);
        referralProgress.recruitmentChanged(entity);
        guardService.writeAuditLog("hr_interview", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateInterview(Long id, HrInterviewPayload payload) {
        long tenantId = guardService.currentTenantId();
        HrInterview existing = interviewMapper.selectScopedById(tenantId, id);
        if (existing == null) {
            throw new HrBusinessException("INTERVIEW_NOT_FOUND", "面试记录不存在：" + id);
        }
        HrInterview before = objectMapper.convertValue(existing, HrInterview.class);
        if (payload.getInterviewRound() != null) {
            existing.setInterviewRound(payload.getInterviewRound());
        }
        if (payload.getInterviewType() != null) {
            existing.setInterviewType(payload.getInterviewType());
        }
        if (payload.getInterviewTime() != null) {
            existing.setInterviewTime(payload.getInterviewTime());
        }
        if (payload.getInterviewEndTime() != null) {
            existing.setInterviewEndTime(payload.getInterviewEndTime());
        }
        if (payload.getInterviewerIds() != null) {
            existing.setInterviewerIds(payload.getInterviewerIds());
        }
        if (payload.getInterviewerNames() != null) {
            existing.setInterviewerNames(payload.getInterviewerNames());
        }
        if (payload.getLocation() != null) {
            existing.setLocation(payload.getLocation());
        }
        if (payload.getEvaluation() != null) {
            existing.setEvaluation(payload.getEvaluation());
        }
        if (payload.getScore() != null) {
            existing.setScore(payload.getScore());
        }
        if (payload.getResult() != null) {
            existing.setResult(payload.getResult());
        }
        if (payload.getStatus() != null) {
            existing.setStatus(payload.getStatus());
        }
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        interviewMapper.updateById(existing);
        referralProgress.recruitmentChanged(existing);
        guardService.writeAuditLog("hr_interview", id, "UPDATE", before, existing);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeInterviewStatus(Long id, String action) {
        long tenantId = guardService.currentTenantId();
        HrInterview existing = interviewMapper.selectScopedById(tenantId, id);
        if (existing == null) {
            throw new HrBusinessException("INTERVIEW_NOT_FOUND", "面试记录不存在：" + id);
        }
        String nextStatus = switch (action == null ? "" : action.trim().toLowerCase(Locale.ROOT)) {
            case "complete" -> "COMPLETED";
            case "cancel" -> "CANCELLED";
            case "pass" -> "PASSED";
            case "fail" -> "FAILED";
            default -> action == null ? existing.getStatus() : action.trim().toUpperCase(Locale.ROOT);
        };
        existing.setStatus(nextStatus);
        if ("PASSED".equals(nextStatus) || "FAILED".equals(nextStatus)) {
            existing.setResult(nextStatus);
            existing.setStatus("COMPLETED");
        }
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        interviewMapper.updateById(existing);
        referralProgress.recruitmentChanged(existing);
    }

    public List<HrOfferVO> listOffers(HrRecruitmentCommonQueryDTO query) {
        long tenantId = guardService.currentTenantId();
        List<HrOffer> rows = offerMapper.selectListByCondition(tenantId, query);
        return enrichOffers(tenantId, rows);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createOffer(HrOfferPayload payload) {
        if (payload == null || payload.getCandidateId() == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "候选人不能为空");
        }
        long tenantId = guardService.currentTenantId();
        recruitmentIdentities.requireCandidate(payload.getCandidateId());
        HrOffer entity = new HrOffer();
        entity.setTenantId(tenantId);
        entity.setOfferNo(StringUtils.hasText(payload.getOfferNo())
                ? payload.getOfferNo().trim() : viewSupport.nextNo("OFR"));
        entity.setCandidateId(payload.getCandidateId());
        entity.setPositionId(payload.getPositionId());
        entity.setSalary(payload.getSalary());
        entity.setExpectedArrivalDate(payload.getExpectedArrivalDate());
        entity.setExpireDate(payload.getExpireDate());
        entity.setOfferContent(payload.getOfferContent());
        entity.setStatus("DRAFT");
        entity.setDeleted(0);
        entity.setVersion(0);
        String operator = guardService.currentUserName();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        offerMapper.insert(entity);
        guardService.writeAuditLog("hr_offer", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateOffer(Long id, HrOfferPayload payload) {
        long tenantId = guardService.currentTenantId();
        HrOffer existing = offerMapper.lockOffer(tenantId, id);
        if (existing == null) {
            throw new HrBusinessException("OFFER_NOT_FOUND", "Offer 不存在：" + id);
        }
        if (!Set.of("DRAFT", "REJECTED").contains(existing.getStatus())) {
            throw new HrBusinessException("INVALID_STATUS", "仅草稿或已驳回的 Offer 可以修改");
        }
        HrOffer before = objectMapper.convertValue(existing, HrOffer.class);
        if (payload.getPositionId() != null) {
            existing.setPositionId(payload.getPositionId());
        }
        if (payload.getSalary() != null) {
            existing.setSalary(payload.getSalary());
        }
        if (payload.getExpectedArrivalDate() != null) {
            existing.setExpectedArrivalDate(payload.getExpectedArrivalDate());
        }
        if (payload.getExpireDate() != null) {
            existing.setExpireDate(payload.getExpireDate());
        }
        if (payload.getOfferContent() != null) {
            existing.setOfferContent(payload.getOfferContent());
        }
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (offerMapper.updateById(existing) != 1) {
            throw new HrBusinessException("CONFLICT", "Offer 已被并发修改，请刷新后重试");
        }
        guardService.writeAuditLog("hr_offer", id, "UPDATE", before, existing);
    }

    /**
     * 唯一入职管道入口：将已通过/已接受的 Offer 幂等转为待入职生命周期申请（ONBOARDING），再经由入职审批与报到生效开通账号与员工档案。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long convertOfferToOnboarding(Long offerId) {
        long tenantId = guardService.currentTenantId();
        HrOffer offer = offerMapper.selectScopedById(tenantId, offerId);
        if (offer == null) {
            throw new HrBusinessException("OFFER_NOT_FOUND", "Offer 不存在：" + offerId);
        }
        if (!Set.of("APPROVED", "SENT", "ACCEPTED").contains(offer.getStatus())) {
            throw new HrBusinessException("INVALID_STATUS", "仅审批通过或已接受的 Offer 可以转入入职办理");
        }
        Long candidateId = offer.getCandidateId();
        if (candidateId != null) {
            Long existedId = lifecycleService.findApplicationIdByCandidate(candidateId, "ONBOARDING");
            if (existedId != null) {
                return existedId;
            }
        }
        HrCandidate candidate = candidateId == null ? null : candidateMapper.selectScopedById(tenantId, candidateId);
        HrRecruitmentRequisition requisition = candidate != null && candidate.getRequisitionId() != null
                ? requisitionMapper.selectScopedById(tenantId, candidate.getRequisitionId()) : null;
        Long positionId = offer.getPositionId() != null ? offer.getPositionId()
                : (requisition != null ? requisition.getPositionId() : null);
        HrPosition position = positionId != null ? positionMapper.selectById(positionId) : null;

        HrLifecycleApplicationPayload payload = new HrLifecycleApplicationPayload();
        payload.setApplicationNo(lifecycleService.nextApplicationNo());
        payload.setType("ONBOARDING");
        payload.setCandidateId(candidateId);
        payload.setName(candidate != null ? candidate.getName() : "");
        payload.setDeptId(requisition != null ? requisition.getDeptId() : null);
        payload.setPostId(position != null ? position.getPostId() : null);
        payload.setPositionId(positionId);
        payload.setEffectiveDate(offer.getExpectedArrivalDate() != null ? offer.getExpectedArrivalDate() : LocalDate.now());
        payload.setStatus("DRAFT");
        payload.setRemark("Offer(" + offer.getOfferNo() + ")转入入职办理");

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("offerId", offer.getId());
        detail.put("offerNo", offer.getOfferNo());
        detail.put("candidateId", candidateId);
        detail.put("name", payload.getName());
        detail.put("deptId", payload.getDeptId());
        detail.put("postId", payload.getPostId());
        detail.put("positionId", positionId);
        detail.put("hireDate", payload.getEffectiveDate());
        if (candidate != null) {
            detail.put("phone", candidate.getPhone());
            detail.put("email", candidate.getEmail());
            detail.put("gender", candidate.getGender());
        }
        if (offer.getSalary() != null) {
            detail.put("salary", offer.getSalary());
        }
        return lifecycleService.createApplication(payload, detail);
    }

    public List<HrRecruitmentChannelVO> listChannels(HrRecruitmentCommonQueryDTO query) {
        long tenantId = guardService.currentTenantId();
        List<HrRecruitmentChannel> rows = channelMapper.selectListByCondition(tenantId, query);
        List<HrRecruitmentChannelVO> result = new ArrayList<>(rows.size());
        for (HrRecruitmentChannel row : rows) {
            HrRecruitmentChannelVO vo = objectMapper.convertValue(row, HrRecruitmentChannelVO.class);
            result.add(guardService.maskIfNotPrivileged(vo, HrRecruitmentChannelVO.class));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createChannel(HrRecruitmentChannelPayload payload) {
        if (payload == null || !StringUtils.hasText(payload.getChannelName())) {
            throw new HrBusinessException("INVALID_PARAMETER", "渠道名称不能为空");
        }
        long tenantId = guardService.currentTenantId();
        HrRecruitmentChannel entity = objectMapper.convertValue(payload, HrRecruitmentChannel.class);
        entity.setId(null);
        entity.setTenantId(tenantId);
        if (!StringUtils.hasText(entity.getChannelCode())) {
            entity.setChannelCode(viewSupport.nextNo("CHN"));
        }
        if (!StringUtils.hasText(entity.getStatus())) {
            entity.setStatus("ACTIVE");
        }
        entity.setDeleted(0);
        entity.setVersion(0);
        String operator = guardService.currentUserName();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        channelMapper.insert(entity);
        guardService.writeAuditLog("hr_recruitment_channel", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateChannel(Long id, HrRecruitmentChannelPayload payload) {
        long tenantId = guardService.currentTenantId();
        HrRecruitmentChannel existing = channelMapper.selectScopedById(tenantId, id);
        if (existing == null) {
            throw new HrBusinessException("CHANNEL_NOT_FOUND", "招聘渠道不存在：" + id);
        }
        HrRecruitmentChannel before = objectMapper.convertValue(existing, HrRecruitmentChannel.class);
        if (payload.getChannelCode() != null) {
            existing.setChannelCode(payload.getChannelCode());
        }
        if (payload.getChannelName() != null) {
            existing.setChannelName(payload.getChannelName());
        }
        if (payload.getChannelType() != null) {
            existing.setChannelType(payload.getChannelType());
        }
        if (payload.getCostAmount() != null) {
            existing.setCostAmount(payload.getCostAmount());
        }
        if (payload.getCostCurrency() != null) {
            existing.setCostCurrency(payload.getCostCurrency());
        }
        if (payload.getContractStart() != null) {
            existing.setContractStart(payload.getContractStart());
        }
        if (payload.getContractEnd() != null) {
            existing.setContractEnd(payload.getContractEnd());
        }
        if (payload.getContactName() != null) {
            existing.setContactName(payload.getContactName());
        }
        if (payload.getContactPhone() != null) {
            existing.setContactPhone(payload.getContactPhone());
        }
        if (payload.getContactEmail() != null) {
            existing.setContactEmail(payload.getContactEmail());
        }
        if (payload.getStatus() != null) {
            existing.setStatus(payload.getStatus());
        }
        if (payload.getRemark() != null) {
            existing.setRemark(payload.getRemark());
        }
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        channelMapper.updateById(existing);
        guardService.writeAuditLog("hr_recruitment_channel", id, "UPDATE", before, existing);
    }

    @Audit(name = "删除招聘渠道", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteChannel(Long id) {
        long tenantId = guardService.currentTenantId();
        HrRecruitmentChannel existing = channelMapper.selectScopedById(tenantId, id);
        if (existing == null) {
            throw new HrBusinessException("CHANNEL_NOT_FOUND", "招聘渠道不存在：" + id);
        }
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        channelMapper.updateById(existing);
        guardService.writeAuditLog("hr_recruitment_channel", id, "DELETE", existing, null);
    }

    private List<HrRecruitmentRequisitionVO> enrichRequisitions(long tenantId, List<HrRecruitmentRequisition> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        Set<Long> deptIds = new LinkedHashSet<>();
        Set<Long> posIds = new LinkedHashSet<>();
        for (HrRecruitmentRequisition r : rows) {
            if (r.getDeptId() != null) {
                deptIds.add(r.getDeptId());
            }
            if (r.getPositionId() != null) {
                posIds.add(r.getPositionId());
            }
        }
        Map<Long, String> deptNames = deptIds.isEmpty() ? Map.of() : orgDirectoryService.findDeptNames(tenantId, deptIds);
        Map<Long, HrPosition> positions = loadPositions(tenantId, posIds);

        List<HrRecruitmentRequisitionVO> result = new ArrayList<>(rows.size());
        for (HrRecruitmentRequisition r : rows) {
            HrRecruitmentRequisitionVO vo = new HrRecruitmentRequisitionVO();
            vo.setId(r.getId());
            vo.setRequisitionNo(r.getRequisitionNo());
            vo.setTitle(r.getTitle());
            vo.setDeptId(r.getDeptId());
            vo.setDeptName(r.getDeptId() == null ? null : deptNames.get(r.getDeptId()));
            vo.setPositionId(r.getPositionId());
            HrPosition pos = r.getPositionId() == null ? null : positions.get(r.getPositionId());
            if (pos != null) {
                vo.setPositionName(pos.getPositionName());
                vo.setPositionCode(pos.getPositionCode());
                vo.setPostId(pos.getPostId());
            }
            vo.setHeadcount(r.getHeadcount());
            vo.setHiredCount(r.getHiredCount());
            vo.setSalaryMin(r.getSalaryMin());
            vo.setSalaryMax(r.getSalaryMax());
            vo.setExpectedArrivalDate(r.getExpectedArrivalDate());
            vo.setReason(r.getReason());
            vo.setRequirements(r.getRequirements());
            vo.setStatus(r.getStatus());
            vo.setStatusDesc(viewSupport.statusDesc(r.getStatus()));
            vo.setProcessInstanceId(r.getProcessInstanceId());
            vo.setCreateBy(r.getCreateBy());
            vo.setUpdateBy(r.getUpdateBy());
            vo.setCreateTime(r.getCreateTime());
            vo.setUpdateTime(r.getUpdateTime());
            result.add(guardService.maskIfNotPrivileged(vo, HrRecruitmentRequisitionVO.class));
        }
        return result;
    }

    private List<HrCandidateVO> enrichCandidates(long tenantId, List<HrCandidate> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        Set<Long> reqIds = new LinkedHashSet<>();
        for (HrCandidate c : rows) {
            if (c.getRequisitionId() != null) {
                reqIds.add(c.getRequisitionId());
            }
        }
        Map<Long, HrRecruitmentRequisition> reqs = new LinkedHashMap<>();
        Set<Long> deptIds = new LinkedHashSet<>();
        Set<Long> posIds = new LinkedHashSet<>();
        if (!reqIds.isEmpty()) {
            for (HrRecruitmentRequisition r : requisitionMapper.selectBatchIds(reqIds)) {
                if (Objects.equals(r.getTenantId(), tenantId)) {
                    reqs.put(r.getId(), r);
                    if (r.getDeptId() != null) {
                        deptIds.add(r.getDeptId());
                    }
                    if (r.getPositionId() != null) {
                        posIds.add(r.getPositionId());
                    }
                }
            }
        }
        Map<Long, String> deptNames = deptIds.isEmpty() ? Map.of() : orgDirectoryService.findDeptNames(tenantId, deptIds);
        Map<Long, HrPosition> positions = loadPositions(tenantId, posIds);

        List<HrCandidateVO> result = new ArrayList<>(rows.size());
        for (HrCandidate c : rows) {
            HrCandidateVO vo = new HrCandidateVO();
            vo.setId(c.getId());
            vo.setCandidateNo(c.getCandidateNo());
            vo.setRequisitionId(c.getRequisitionId());
            vo.setName(c.getName());
            vo.setGender(c.getGender());
            vo.setPhone(c.getPhone());
            vo.setEmail(c.getEmail());
            vo.setSource(c.getSource());
            vo.setSourceDesc(viewSupport.sourceDesc(c.getSource()));
            vo.setChannelId(c.getChannelId());
            vo.setStatus(c.getStatus());
            vo.setStatusDesc(viewSupport.statusDesc(c.getStatus()));
            vo.setRejectReason(c.getRejectReason());
            vo.setResumeAttachmentUrls(c.getResumeAttachmentUrls());
            vo.setCreateBy(c.getCreateBy());
            vo.setUpdateBy(c.getUpdateBy());
            vo.setCreateTime(c.getCreateTime());
            vo.setUpdateTime(c.getUpdateTime());
            HrRecruitmentRequisition req = c.getRequisitionId() == null ? null : reqs.get(c.getRequisitionId());
            if (req != null) {
                vo.setRequisitionNo(req.getRequisitionNo());
                vo.setDeptId(req.getDeptId());
                vo.setDeptName(req.getDeptId() == null ? null : deptNames.get(req.getDeptId()));
                vo.setPositionId(req.getPositionId());
                HrPosition pos = req.getPositionId() == null ? null : positions.get(req.getPositionId());
                if (pos != null) {
                    vo.setPositionName(pos.getPositionName());
                }
                if (req.getExpectedArrivalDate() != null) {
                    vo.setExpectedArrivalDate(req.getExpectedArrivalDate().toString());
                }
            }
            result.add(guardService.maskIfNotPrivileged(vo, HrCandidateVO.class));
        }
        return result;
    }

    private List<HrInterviewVO> enrichInterviews(long tenantId, List<HrInterview> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        Set<Long> candidateIds = new LinkedHashSet<>();
        for (HrInterview row : rows) {
            if (row.getCandidateId() != null) {
                candidateIds.add(row.getCandidateId());
            }
        }
        Map<Long, HrCandidateVO> candidateMap = new LinkedHashMap<>();
        if (!candidateIds.isEmpty()) {
            List<HrCandidate> cands = candidateMapper.selectBatchIds(candidateIds).stream()
                    .filter(c -> Objects.equals(c.getTenantId(), tenantId)).toList();
            for (HrCandidateVO cvo : enrichCandidates(tenantId, cands)) {
                candidateMap.put(cvo.getId(), cvo);
            }
        }
        List<HrInterviewVO> result = new ArrayList<>(rows.size());
        for (HrInterview row : rows) {
            HrInterviewVO vo = new HrInterviewVO();
            vo.setId(row.getId());
            vo.setCandidateId(row.getCandidateId());
            vo.setInterviewRound(row.getInterviewRound());
            vo.setInterviewRoundName(viewSupport.interviewRoundName(row.getInterviewRound()));
            vo.setInterviewType(row.getInterviewType());
            vo.setInterviewTypeName(viewSupport.interviewTypeName(row.getInterviewType()));
            vo.setInterviewTime(row.getInterviewTime());
            vo.setInterviewEndTime(row.getInterviewEndTime());
            vo.setLocation(row.getLocation());
            vo.setMeetingRoomName(row.getLocation());
            vo.setEvaluation(row.getEvaluation());
            vo.setScore(row.getScore());
            vo.setResult(row.getResult());
            vo.setStatus(row.getStatus());
            String desc = viewSupport.statusDesc(row.getStatus());
            vo.setStatusName(desc);
            vo.setStatusDesc(desc);
            vo.setInterviewerIds(row.getInterviewerIds());
            vo.setInterviewerNames(row.getInterviewerNames());
            vo.setCreateBy(row.getCreateBy());
            vo.setUpdateBy(row.getUpdateBy());
            vo.setCreateTime(row.getCreateTime());
            vo.setUpdateTime(row.getUpdateTime());
            HrCandidateVO cand = row.getCandidateId() == null ? null : candidateMap.get(row.getCandidateId());
            if (cand != null) {
                vo.setCandidateName(cand.getName());
                vo.setPositionName(cand.getPositionName());
            }
            result.add(vo);
        }
        return result;
    }

    private List<HrOfferVO> enrichOffers(long tenantId, List<HrOffer> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        Set<Long> candidateIds = new LinkedHashSet<>();
        Set<Long> posIds = new LinkedHashSet<>();
        for (HrOffer row : rows) {
            if (row.getCandidateId() != null) {
                candidateIds.add(row.getCandidateId());
            }
            if (row.getPositionId() != null) {
                posIds.add(row.getPositionId());
            }
        }
        Map<Long, HrCandidateVO> candidateMap = new LinkedHashMap<>();
        if (!candidateIds.isEmpty()) {
            List<HrCandidate> cands = candidateMapper.selectBatchIds(candidateIds).stream()
                    .filter(c -> Objects.equals(c.getTenantId(), tenantId)).toList();
            for (HrCandidateVO cvo : enrichCandidates(tenantId, cands)) {
                candidateMap.put(cvo.getId(), cvo);
            }
        }
        Map<Long, HrPosition> positions = loadPositions(tenantId, posIds);

        List<HrOfferVO> result = new ArrayList<>(rows.size());
        for (HrOffer row : rows) {
            HrOfferVO vo = new HrOfferVO();
            vo.setId(row.getId());
            vo.setOfferNo(row.getOfferNo());
            vo.setCandidateId(row.getCandidateId());
            vo.setPositionId(row.getPositionId());
            vo.setSalary(row.getSalary());
            vo.setExpectedArrivalDate(row.getExpectedArrivalDate());
            vo.setExpireDate(row.getExpireDate());
            vo.setOfferContent(row.getOfferContent());
            vo.setStatus(row.getStatus());
            vo.setStatusDesc(viewSupport.statusDesc(row.getStatus()));
            vo.setProcessInstanceId(row.getProcessInstanceId());
            vo.setCreateBy(row.getCreateBy());
            vo.setUpdateBy(row.getUpdateBy());
            vo.setCreateTime(row.getCreateTime());
            vo.setUpdateTime(row.getUpdateTime());
            HrCandidateVO cand = row.getCandidateId() == null ? null : candidateMap.get(row.getCandidateId());
            if (cand != null) {
                vo.setCandidateName(cand.getName());
                vo.setDeptId(cand.getDeptId());
                vo.setDeptName(cand.getDeptName());
                if (vo.getPositionId() == null) {
                    vo.setPositionId(cand.getPositionId());
                }
                vo.setPositionName(cand.getPositionName());
            }
            HrPosition pos = row.getPositionId() == null ? null : positions.get(row.getPositionId());
            if (pos != null) {
                vo.setPositionName(pos.getPositionName());
            }
            result.add(guardService.maskIfNotPrivileged(vo, HrOfferVO.class));
        }
        return result;
    }

    private Map<Long, HrPosition> loadPositions(long tenantId, Set<Long> posIds) {
        Map<Long, HrPosition> map = new LinkedHashMap<>();
        if (posIds == null || posIds.isEmpty()) {
            return map;
        }
        for (HrPosition p : positionMapper.selectBatchIds(posIds)) {
            if (Objects.equals(p.getTenantId(), tenantId)) {
                map.put(p.getId(), p);
            }
        }
        return map;
    }

    private HrRecruitmentRequisition requireRequisition(long tenantId, Long id) {
        HrRecruitmentRequisition req = id == null ? null : requisitionMapper.selectScopedById(tenantId, id);
        if (req == null) {
            throw new HrBusinessException("REQUISITION_NOT_FOUND", "招聘需求不存在：" + id);
        }
        return req;
    }
}
