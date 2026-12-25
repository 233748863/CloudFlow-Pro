package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.HrCandidatePayload;
import com.cloudflow.hr.domain.dto.HrInterviewPayload;
import com.cloudflow.hr.domain.dto.HrOfferPayload;
import com.cloudflow.hr.domain.dto.HrRecruitmentChannelPayload;
import com.cloudflow.hr.domain.dto.HrRecruitmentRequisitionPayload;
import com.cloudflow.hr.domain.dto.HrResumeParsedFieldsPayload;
import com.cloudflow.hr.domain.dto.recruitment.HrRecruitmentCommonQueryDTO;
import com.cloudflow.hr.domain.dto.recruitment.HrResumeParseDTO;
import com.cloudflow.hr.domain.vo.recruitment.HrCandidateVO;
import com.cloudflow.hr.domain.vo.recruitment.HrChannelStatVO;
import com.cloudflow.hr.domain.vo.recruitment.HrInterviewVO;
import com.cloudflow.hr.domain.vo.recruitment.HrOfferVO;
import com.cloudflow.hr.domain.vo.recruitment.HrRecruitmentChannelVO;
import com.cloudflow.hr.domain.vo.recruitment.HrRecruitmentRequisitionVO;
import com.cloudflow.hr.domain.vo.recruitment.HrResumeParsedFieldVO;
import com.cloudflow.hr.service.HrRecruitmentApprovalService;
import com.cloudflow.hr.service.HrRecruitmentService;
import com.cloudflow.hr.service.IHrRecruitmentChannelService;
import com.cloudflow.hr.service.IHrResumeParserService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 招聘管理统一控制器（招聘需求、候选人、面试评价、Offer 审批与转入职、招聘渠道、简历解析）。
 */
@RestController
@RequestMapping("/recruitment")
@RequiredArgsConstructor
public class HrRecruitmentController {

    private final HrRecruitmentService recruitmentService;
    private final HrRecruitmentApprovalService approvalService;
    private final IHrRecruitmentChannelService channelService;
    private final IHrResumeParserService resumeParserService;

    @GetMapping("/requisitions")
    @SaCheckPermission("hr:recruitment:list")
    public R<PageResult<HrRecruitmentRequisitionVO>> listRequisitions(
            @Validated @ModelAttribute HrRecruitmentCommonQueryDTO query) {
        return R.ok(recruitmentService.pageRequisitions(query));
    }

    @SysLog("新增HR招聘需求")
    @RepeatSubmit
    @PostMapping("/requisitions")
    @SaCheckPermission("hr:recruitment:add")
    public R<Long> createRequisition(@RequestBody HrRecruitmentRequisitionPayload payload) {
        return R.ok(recruitmentService.createRequisition(payload));
    }

    @SysLog("修改HR招聘需求")
    @PutMapping("/requisitions/{id}")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Void> updateRequisition(@PathVariable Long id,
                                     @RequestBody HrRecruitmentRequisitionPayload payload) {
        recruitmentService.updateRequisition(id, payload);
        return R.ok();
    }

    @SysLog("变更HR招聘需求状态")
    @RepeatSubmit
    @PostMapping("/requisitions/{id}/{action}")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Void> changeRequisitionStatus(@PathVariable Long id, @PathVariable String action) {
        recruitmentService.changeRequisitionStatus(id, action);
        return R.ok();
    }

    @GetMapping("/candidates")
    @SaCheckPermission("hr:recruitment:list")
    public R<PageResult<HrCandidateVO>> listCandidates(
            @Validated @ModelAttribute HrRecruitmentCommonQueryDTO query) {
        return R.ok(recruitmentService.pageCandidates(query));
    }

    @SysLog("新增HR候选人")
    @RepeatSubmit
    @PostMapping("/candidates")
    @SaCheckPermission("hr:recruitment:add")
    public R<Long> createCandidate(@RequestBody HrCandidatePayload payload) {
        return R.ok(recruitmentService.createCandidate(payload));
    }

    @SysLog("修改HR候选人")
    @PutMapping("/candidates/{id}")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Void> updateCandidate(@PathVariable Long id, @RequestBody HrCandidatePayload payload) {
        recruitmentService.updateCandidate(id, payload);
        return R.ok();
    }

    @SysLog("更新HR候选人状态")
    @PutMapping("/candidates/{id}/status")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Void> updateCandidateStatus(@PathVariable Long id,
                                         @RequestParam String status,
                                         @RequestParam(required = false) String rejectReason) {
        recruitmentService.updateCandidateStatus(id, status, rejectReason);
        return R.ok();
    }

    @GetMapping("/interviews")
    @SaCheckPermission("hr:recruitment:list")
    public R<List<HrInterviewVO>> listInterviews(
            @Validated @ModelAttribute HrRecruitmentCommonQueryDTO query) {
        return R.ok(recruitmentService.listInterviews(query));
    }

    @SysLog("新增HR面试")
    @RepeatSubmit
    @PostMapping("/interviews")
    @SaCheckPermission("hr:recruitment:add")
    public R<Long> createInterview(@RequestBody HrInterviewPayload payload) {
        return R.ok(recruitmentService.createInterview(payload));
    }

    @SysLog("修改HR面试")
    @PutMapping("/interviews/{id}")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Void> updateInterview(@PathVariable Long id, @RequestBody HrInterviewPayload payload) {
        recruitmentService.updateInterview(id, payload);
        return R.ok();
    }

    @SysLog("变更HR面试状态")
    @RepeatSubmit
    @PostMapping("/interviews/{id}/{action}")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Void> changeInterviewStatus(@PathVariable Long id, @PathVariable String action) {
        recruitmentService.changeInterviewStatus(id, action);
        return R.ok();
    }

    @GetMapping("/offers")
    @SaCheckPermission("hr:recruitment:list")
    public R<List<HrOfferVO>> listOffers(@Validated @ModelAttribute HrRecruitmentCommonQueryDTO query) {
        return R.ok(recruitmentService.listOffers(query));
    }

    @SysLog("新增HR Offer")
    @RepeatSubmit
    @PostMapping("/offers")
    @SaCheckPermission("hr:recruitment:add")
    public R<Long> createOffer(@RequestBody HrOfferPayload payload) {
        return R.ok(recruitmentService.createOffer(payload));
    }

    @SysLog("修改HR Offer")
    @PutMapping("/offers/{id}")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Void> updateOffer(@PathVariable Long id, @RequestBody HrOfferPayload payload) {
        recruitmentService.updateOffer(id, payload);
        return R.ok();
    }

    @SysLog("Offer转入入职")
    @RepeatSubmit
    @PostMapping("/offers/{id}/convert-to-onboarding")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Long> convertOfferToOnboarding(@PathVariable Long id) {
        return R.ok(recruitmentService.convertOfferToOnboarding(id));
    }

    @SysLog("变更HR Offer状态")
    @RepeatSubmit
    @PostMapping("/offers/{id}/{action}")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Void> changeOfferStatus(@PathVariable Long id, @PathVariable String action) {
        approvalService.changeStatus(id, action);
        return R.ok();
    }

    @GetMapping("/channels")
    @SaCheckPermission("hr:recruitment:list")
    public R<List<HrRecruitmentChannelVO>> listChannels(
            @Validated @ModelAttribute HrRecruitmentCommonQueryDTO query) {
        return R.ok(recruitmentService.listChannels(query));
    }

    @SysLog("新增HR招聘渠道")
    @RepeatSubmit
    @PostMapping("/channels")
    @SaCheckPermission("hr:recruitment:add")
    public R<Long> createChannel(@RequestBody HrRecruitmentChannelPayload payload) {
        return R.ok(recruitmentService.createChannel(payload));
    }

    @SysLog("修改HR招聘渠道")
    @PutMapping("/channels/{id}")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Void> updateChannel(@PathVariable Long id,
                                 @RequestBody HrRecruitmentChannelPayload payload) {
        recruitmentService.updateChannel(id, payload);
        return R.ok();
    }

    @SysLog("删除HR招聘渠道")
    @DeleteMapping("/channels/{id}")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Void> deleteChannel(@PathVariable Long id) {
        recruitmentService.deleteChannel(id);
        return R.ok();
    }

    @GetMapping("/channels/stats")
    @SaCheckPermission("hr:recruitment:list")
    public R<List<HrChannelStatVO>> channelStats() {
        return R.ok(channelService.channelStats());
    }

    @SysLog("触发HR简历解析")
    @RepeatSubmit
    @PostMapping("/resume/parse")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Long> parseResume(@Validated @RequestBody HrResumeParseDTO dto) {
        return R.ok(resumeParserService.parseResume(dto.getCandidateId(), dto.getResumeUrl(),
                dto.getRawText() == null ? "" : dto.getRawText()));
    }

    @GetMapping("/resume/parsed")
    @SaCheckPermission("hr:recruitment:list")
    public R<List<HrResumeParsedFieldVO>> listParsed(@RequestParam Long candidateId) {
        return R.ok(resumeParserService.listParsed(candidateId));
    }

    @PutMapping("/resume/parsed/{id}")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Void> updateParsed(@PathVariable Long id, @RequestBody HrResumeParsedFieldsPayload payload) {
        resumeParserService.updateParsed(id, payload);
        return R.ok();
    }

    @SysLog("HR复核简历解析-确认")
    @RepeatSubmit
    @PostMapping("/resume/parsed/{id}/confirm")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Void> confirmParsed(@PathVariable Long id) {
        resumeParserService.confirmParsed(id);
        return R.ok();
    }

    @SysLog("HR复核简历解析-驳回")
    @RepeatSubmit
    @PostMapping("/resume/parsed/{id}/reject")
    @SaCheckPermission("hr:recruitment:edit")
    public R<Void> rejectParsed(@PathVariable Long id, @RequestParam(required = false) String reason) {
        resumeParserService.rejectParsed(id, reason);
        return R.ok();
    }
}
