package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.dispute.HrDisputeArbitrationDTO;
import com.cloudflow.hr.domain.dto.dispute.HrDisputeEvidenceDTO;
import com.cloudflow.hr.domain.dto.dispute.HrDisputeMediationDTO;
import com.cloudflow.hr.domain.dto.dispute.HrLaborDisputeDTO;
import com.cloudflow.hr.domain.dto.dispute.HrLaborDisputeQueryDTO;
import com.cloudflow.hr.domain.vo.dispute.HrDisputeArbitrationVO;
import com.cloudflow.hr.domain.vo.dispute.HrDisputeEvidenceVO;
import com.cloudflow.hr.domain.vo.dispute.HrDisputeMediationVO;
import com.cloudflow.hr.domain.vo.dispute.HrLaborDisputeDetailVO;
import com.cloudflow.hr.domain.vo.dispute.HrLaborDisputeVO;
import com.cloudflow.hr.service.HrDisputeEvidenceService;
import com.cloudflow.hr.service.HrGrievanceService;
import com.cloudflow.hr.service.IHrDisputeArbitrationService;
import com.cloudflow.hr.service.IHrDisputeMediationService;
import com.cloudflow.hr.service.IHrLaborDisputeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * HR 劳动争议统一管理 Controller（主单 + 调解 + 仲裁 + 证据 + 聚合详情，单类单文件）。
 */
@RestController
@RequestMapping("/labor/disputes")
@RequiredArgsConstructor
public class HrLaborDisputeController {

    private final IHrLaborDisputeService hrLaborDisputeService;
    private final IHrDisputeMediationService hrDisputeMediationService;
    private final IHrDisputeArbitrationService hrDisputeArbitrationService;
    private final HrGrievanceService grievanceService;
    private final HrDisputeEvidenceService evidenceService;

    @GetMapping
    @SaCheckPermission("hr:dispute:list")
    public R<PageResult<HrLaborDisputeVO>> page(@Validated @ModelAttribute HrLaborDisputeQueryDTO query) {
        return R.ok(hrLaborDisputeService.page(query));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("hr:dispute:list")
    public R<HrLaborDisputeVO> get(@PathVariable Long id) {
        return R.ok(hrLaborDisputeService.get(id));
    }

    @GetMapping("/{id}/detail")
    @SaCheckPermission("hr:dispute:list")
    public R<HrLaborDisputeDetailVO> detail(@PathVariable Long id) {
        HrLaborDisputeVO dispute = hrLaborDisputeService.get(id);
        PageResult<HrDisputeMediationVO> mediations = hrDisputeMediationService.listByDispute(id);
        PageResult<HrDisputeArbitrationVO> arbitrations = hrDisputeArbitrationService.listByDispute(id);
        PageResult<HrDisputeEvidenceVO> evidence = hrLaborDisputeService.listEvidence(id);
        return R.ok(new HrLaborDisputeDetailVO(
                dispute,
                mediations.getItems(),
                arbitrations.getItems(),
                evidence.getItems()));
    }

    @SysLog("登记劳动争议")
    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("hr:dispute:register")
    public R<Long> register(@Validated @RequestBody HrLaborDisputeDTO dto) {
        return R.ok(hrLaborDisputeService.registerDispute(dto));
    }

    @SysLog("修改劳动争议")
    @PutMapping("/{id}")
    @SaCheckPermission("hr:dispute:register")
    public R<Void> update(@PathVariable Long id, @Validated @RequestBody HrLaborDisputeDTO dto) {
        hrLaborDisputeService.updateDispute(id, dto);
        return R.ok();
    }

    @SysLog("提交劳动争议审批")
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    @SaCheckPermission("hr:dispute:register")
    public R<String> submit(@PathVariable Long id) {
        return R.ok(hrLaborDisputeService.submitWorkflow(id));
    }

    @SysLog("关闭劳动争议")
    @RepeatSubmit
    @PostMapping("/{id}/close")
    @SaCheckPermission("hr:dispute:close")
    public R<Void> close(@PathVariable Long id,
                         @RequestParam(required = false) String reason) {
        hrLaborDisputeService.close(id, reason);
        return R.ok();
    }

    @GetMapping("/{id}/evidence")
    @SaCheckPermission("hr:dispute:list")
    public R<PageResult<HrDisputeEvidenceVO>> listEvidence(@PathVariable Long id) {
        return R.ok(hrLaborDisputeService.listEvidence(id));
    }

    @SysLog("上传争议证据")
    @RepeatSubmit
    @PostMapping(value = "/{id}/evidence", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @SaCheckPermission("hr:dispute:evidence:upload")
    public R<Long> uploadEvidence(@PathVariable Long id,
                                  @RequestParam MultipartFile file,
                                  @Validated @ModelAttribute HrDisputeEvidenceDTO dto) {
        return R.ok(evidenceService.upload(id, file, dto));
    }

    @GetMapping("/{id}/evidence-files/{fileId}")
    @SaCheckPermission("hr:dispute:list")
    public ResponseEntity<byte[]> downloadEvidence(@PathVariable Long id, @PathVariable Long fileId) {
        return evidenceService.download(id, fileId);
    }

    @GetMapping("/{id}/grievance-files/{fileId}")
    @SaCheckPermission("hr:dispute:list")
    public ResponseEntity<byte[]> downloadGrievanceFile(@PathVariable Long id, @PathVariable Long fileId) {
        return grievanceService.downloadDisputeFile(id, fileId);
    }

    @GetMapping("/{disputeId}/mediations")
    @SaCheckPermission("hr:dispute:mediation")
    public R<PageResult<HrDisputeMediationVO>> listMediations(@PathVariable Long disputeId) {
        return R.ok(hrDisputeMediationService.listByDispute(disputeId));
    }

    @SysLog("新增争议调解记录")
    @RepeatSubmit
    @PostMapping("/{disputeId}/mediations")
    @SaCheckPermission("hr:dispute:mediation")
    public R<Long> createMediation(@PathVariable Long disputeId,
                                   @Validated @RequestBody HrDisputeMediationDTO dto) {
        return R.ok(hrDisputeMediationService.createMediation(disputeId, dto));
    }

    @SysLog("修改争议调解记录")
    @PutMapping("/{disputeId}/mediations/{mediationId}")
    @SaCheckPermission("hr:dispute:mediation")
    public R<Void> updateMediation(@PathVariable Long disputeId,
                                   @PathVariable Long mediationId,
                                   @Validated @RequestBody HrDisputeMediationDTO dto) {
        hrDisputeMediationService.updateMediation(mediationId, dto);
        return R.ok();
    }

    @GetMapping("/{disputeId}/arbitrations")
    @SaCheckPermission("hr:dispute:arbitration")
    public R<PageResult<HrDisputeArbitrationVO>> listArbitrations(@PathVariable Long disputeId) {
        return R.ok(hrDisputeArbitrationService.listByDispute(disputeId));
    }

    @SysLog("新增争议仲裁记录")
    @RepeatSubmit
    @PostMapping("/{disputeId}/arbitrations")
    @SaCheckPermission("hr:dispute:arbitration")
    public R<Long> createArbitration(@PathVariable Long disputeId,
                                     @Validated @RequestBody HrDisputeArbitrationDTO dto) {
        return R.ok(hrDisputeArbitrationService.createArbitration(disputeId, dto));
    }

    @SysLog("修改争议仲裁记录")
    @PutMapping("/{disputeId}/arbitrations/{arbitrationId}")
    @SaCheckPermission("hr:dispute:arbitration")
    public R<Void> updateArbitration(@PathVariable Long disputeId,
                                     @PathVariable Long arbitrationId,
                                     @Validated @RequestBody HrDisputeArbitrationDTO dto) {
        hrDisputeArbitrationService.updateArbitration(arbitrationId, dto);
        return R.ok();
    }
}
