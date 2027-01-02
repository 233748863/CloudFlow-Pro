package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.HrAttendanceCheckinPayload;
import com.cloudflow.hr.domain.dto.HrBankCardPayload;
import com.cloudflow.hr.domain.dto.HrCertificateRequestPayload;
import com.cloudflow.hr.domain.dto.HrContractSignaturePayload;
import com.cloudflow.hr.domain.dto.HrFamilyMemberPayload;
import com.cloudflow.hr.domain.dto.HrGrievanceAction;
import com.cloudflow.hr.domain.dto.HrGrievanceQuery;
import com.cloudflow.hr.domain.dto.HrGrievanceRequest;
import com.cloudflow.hr.domain.dto.HrTaxDeductionPayload;
import com.cloudflow.hr.domain.dto.ess.HrEssCommonQueryDTO;
import com.cloudflow.hr.domain.vo.compensation.HrTaxDeductionVO;
import com.cloudflow.hr.domain.vo.employee.HrEmployeeProfileSensitiveVO;
import com.cloudflow.hr.domain.vo.ess.HrBankCardVO;
import com.cloudflow.hr.domain.vo.ess.HrBenefitPaymentVO;
import com.cloudflow.hr.domain.vo.ess.HrCertificateRequestVO;
import com.cloudflow.hr.domain.vo.ess.HrContractSignatureVO;
import com.cloudflow.hr.domain.vo.ess.HrEmployeeContractVO;
import com.cloudflow.hr.domain.vo.ess.HrEssGenerateVO;
import com.cloudflow.hr.domain.vo.ess.HrEssOverviewVO;
import com.cloudflow.hr.domain.vo.ess.HrEssPortalSummaryVO;
import com.cloudflow.hr.domain.vo.ess.HrFamilyMemberVO;
import com.cloudflow.hr.domain.vo.ess.HrSalarySlipVO;
import com.cloudflow.hr.domain.vo.ess.HrTaxProofUploadVO;
import com.cloudflow.hr.domain.vo.grievance.HrGrievanceDetailVO;
import com.cloudflow.hr.domain.vo.grievance.HrGrievanceUploadVO;
import com.cloudflow.hr.domain.vo.grievance.HrGrievanceVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.service.HrAttendanceBusinessService;
import com.cloudflow.hr.service.HrAttendancePhotoService;
import com.cloudflow.hr.service.HrEmployeeService;
import com.cloudflow.hr.service.HrEssSupport;
import com.cloudflow.hr.service.HrGrievanceService;
import com.cloudflow.hr.service.HrPayrollConfigurationService;
import com.cloudflow.hr.service.HrRuleProofService;
import com.cloudflow.hr.service.HrSalarySlipPrintService;
import com.cloudflow.hr.service.IHrCertificateService;
import com.cloudflow.hr.service.IHrContractSignatureService;
import com.cloudflow.hr.service.IHrEssService;
import com.cloudflow.hr.service.dto.HrFileDownload;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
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
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

/**
 * HR 员工自助中心统一工作台 Controller（单类单文件，100% 强类型 VO）。
 */
@RestController
@RequestMapping("/ess")
@RequiredArgsConstructor
public class HrEssWorkspaceController {

    private final IHrEssService hrEssService;
    private final IHrCertificateService hrCertificateService;
    private final IHrContractSignatureService hrContractSignatureService;
    private final HrSalarySlipPrintService salarySlipPrintService;
    private final HrPayrollConfigurationService payrollConfigurationService;
    private final HrRuleProofService ruleProofService;
    private final HrGrievanceService grievanceService;
    private final HrEssSupport essSupport;
    private final HrAttendanceBusinessService attendanceBusinessService;
    private final HrAttendancePhotoService attendancePhotoService;
    private final HrEmployeeService employeeService;

    // ==================== 门户总览 BFF ====================

    @GetMapping("/attendance/today")
    @SaCheckPermission("hr:ess:view")
    public R<HrAttendanceBusinessService.TodayAttendance> todayAttendance() {
        return R.ok(attendanceBusinessService.today(essSupport.currentEmployeeId()));
    }

    @PostMapping("/attendance/photos")
    @SaCheckPermission("hr:ess:view")
    @RepeatSubmit
    @SysLog("自助打卡照片上传")
    public R<HrAttendancePhotoService.Uploaded> uploadAttendancePhoto(@RequestParam("file") MultipartFile file) {
        return R.ok(attendancePhotoService.upload(file, essSupport.currentEmployeeId()));
    }

    @PostMapping("/attendance/checkins")
    @SaCheckPermission("hr:ess:view")
    @RepeatSubmit
    @SysLog("员工自助打卡")
    public R<Long> submitSelfCheckin(@RequestBody HrAttendanceCheckinPayload payload) {
        HrAttendanceCheckinPayload safePayload = payload == null ? new HrAttendanceCheckinPayload() : payload;
        safePayload.setEmployeeId(essSupport.currentEmployeeId());
        if (safePayload.getCheckTime() == null) {
            safePayload.setCheckTime(LocalDateTime.now());
        }
        return R.ok(attendanceBusinessService.checkin(safePayload));
    }

    @GetMapping("/overview")
    @SaCheckPermission("hr:ess:view")
    public R<HrEssOverviewVO> overview() {
        return R.ok(hrEssService.overview());
    }

    @GetMapping("/portal/summary")
    @SaCheckPermission("hr:ess:view")
    public R<HrEssPortalSummaryVO> portalSummary() {
        return R.ok(hrEssService.portalSummary());
    }

    @GetMapping("/profile-sensitive")
    @SaCheckPermission("hr:ess:view")
    public R<HrEmployeeProfileSensitiveVO> myProfileSensitive() {
        return R.ok(employeeService.getEmployeeSensitive(essSupport.currentEmployeeId()));
    }

    // ==================== 工资条 ====================

    @GetMapping("/salary-slips")
    @SaCheckPermission("hr:ess:slip:view")
    public R<PageResult<HrSalarySlipVO>> pageSalarySlips(@Validated @ModelAttribute HrEssCommonQueryDTO query) {
        return R.ok(hrEssService.pageMySalarySlipVOs(query));
    }

    @GetMapping("/salary-slips/{id}")
    @SaCheckPermission("hr:ess:slip:view")
    public R<HrSalarySlipVO> getSalarySlip(@PathVariable Long id) {
        return R.ok(hrEssService.getMySalarySlipVO(id));
    }

    @GetMapping("/salary-slips/{id}/pdf")
    @SaCheckPermission("hr:ess:slip:view")
    public ResponseEntity<byte[]> printSalarySlip(@PathVariable Long id) {
        return salarySlipPrintService.response(hrEssService.getMySalarySlip(id));
    }

    @SysLog("生成HR月度工资条")
    @RepeatSubmit
    @PostMapping("/salary-slips/generate")
    @SaCheckPermission("hr:ess:slip:generate")
    public R<HrEssGenerateVO> generateSalarySlips(@RequestParam String periodMonth,
                                                  @RequestParam(required = false) Long employeeId) {
        int created = hrEssService.generateSalarySlips(periodMonth, employeeId);
        return R.ok(new HrEssGenerateVO(periodMonth, created));
    }

    @SysLog("员工确认HR工资条")
    @RepeatSubmit
    @PostMapping("/salary-slips/{id}/confirm")
    @SaCheckPermission("hr:ess:slip:confirm")
    public R<Void> confirmSalarySlip(@PathVariable Long id) {
        hrEssService.confirmSalarySlip(id);
        return R.ok();
    }

    // ==================== 银行卡 ====================

    @GetMapping("/bank-cards")
    @SaCheckPermission("hr:ess:bankcard:edit")
    public R<List<HrBankCardVO>> listBankCards() {
        return R.ok(hrEssService.listMyBankCards());
    }

    @SysLog("新增HR员工银行卡")
    @RepeatSubmit
    @PostMapping("/bank-cards")
    @SaCheckPermission("hr:ess:bankcard:edit")
    public R<Long> createBankCard(@RequestBody HrBankCardPayload payload) {
        return R.ok(hrEssService.createBankCard(payload));
    }

    @SysLog("修改HR员工银行卡")
    @PutMapping("/bank-cards/{id}")
    @SaCheckPermission("hr:ess:bankcard:edit")
    public R<Void> updateBankCard(@PathVariable Long id, @RequestBody HrBankCardPayload payload) {
        hrEssService.updateBankCard(id, payload);
        return R.ok();
    }

    @SysLog("删除HR员工银行卡")
    @DeleteMapping("/bank-cards/{id}")
    @SaCheckPermission("hr:ess:bankcard:edit")
    public R<Void> deleteBankCard(@PathVariable Long id) {
        hrEssService.deleteBankCard(id);
        return R.ok();
    }

    // ==================== 家庭成员 ====================

    @GetMapping("/family-members")
    @SaCheckPermission("hr:ess:family:edit")
    public R<List<HrFamilyMemberVO>> listFamilyMembers() {
        return R.ok(hrEssService.listMyFamilyMembers());
    }

    @SysLog("新增HR员工家属")
    @RepeatSubmit
    @PostMapping("/family-members")
    @SaCheckPermission("hr:ess:family:edit")
    public R<Long> createFamilyMember(@RequestBody HrFamilyMemberPayload payload) {
        return R.ok(hrEssService.createFamilyMember(payload));
    }

    @SysLog("修改HR员工家属")
    @PutMapping("/family-members/{id}")
    @SaCheckPermission("hr:ess:family:edit")
    public R<Void> updateFamilyMember(@PathVariable Long id, @RequestBody HrFamilyMemberPayload payload) {
        hrEssService.updateFamilyMember(id, payload);
        return R.ok();
    }

    @SysLog("删除HR员工家属")
    @DeleteMapping("/family-members/{id}")
    @SaCheckPermission("hr:ess:family:edit")
    public R<Void> deleteFamilyMember(@PathVariable Long id) {
        hrEssService.deleteFamilyMember(id);
        return R.ok();
    }

    // ==================== 福利缴费明细 ====================

    @GetMapping("/benefit-payments")
    @SaCheckPermission("hr:ess:benefit:view")
    public R<List<HrBenefitPaymentVO>> listBenefitPayments(@Validated @ModelAttribute HrEssCommonQueryDTO query) {
        return R.ok(hrEssService.listBenefitPayments(query));
    }

    @SysLog("生成HR月度福利明细")
    @RepeatSubmit
    @PostMapping("/benefit-payments/generate")
    @SaCheckPermission("hr:ess:benefit:generate")
    public R<HrEssGenerateVO> generateBenefitPayments(@RequestParam String periodMonth,
                                                      @RequestParam(required = false) Long employeeId) {
        int created = hrEssService.generateBenefitPayments(periodMonth, employeeId);
        return R.ok(new HrEssGenerateVO(periodMonth, created));
    }

    // ==================== 证明开具 ====================

    @GetMapping("/certificates")
    @SaCheckPermission("hr:ess:cert:view")
    public R<PageResult<HrCertificateRequestVO>> pageCertificates(@Validated @ModelAttribute HrEssCommonQueryDTO query) {
        return R.ok(hrEssService.pageMyCertificates(query));
    }

    @GetMapping("/certificates/{id}")
    @SaCheckPermission("hr:ess:cert:view")
    public R<HrCertificateRequestVO> getCertificate(@PathVariable Long id) {
        return R.ok(hrEssService.getMyCertificate(id));
    }

    @SysLog("发起HR证明开具")
    @RepeatSubmit
    @PostMapping("/certificates")
    @SaCheckPermission("hr:ess:cert:apply")
    public R<Long> submitCertificate(@RequestBody HrCertificateRequestPayload payload) {
        return R.ok(hrCertificateService.submit(payload));
    }

    @SysLog("撤销HR证明开具")
    @RepeatSubmit
    @PostMapping("/certificates/{id}/cancel")
    @SaCheckPermission("hr:ess:cert:cancel")
    public R<Void> cancelCertificate(@PathVariable Long id) {
        hrCertificateService.cancel(id);
        return R.ok();
    }

    @GetMapping("/certificates/{id}/pdf")
    @SaCheckPermission("hr:ess:cert:view")
    public ResponseEntity<byte[]> downloadCertificatePdf(@PathVariable Long id) {
        HrFileDownload result = hrCertificateService.downloadPdf(id);
        String fileName = result.getFileName();
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"" + fileName + "\"; filename*=UTF-8''" + encoded);
        return new ResponseEntity<>(result.getBytes(), headers, 200);
    }

    // ==================== 电子合同签署 ====================

    @GetMapping("/contracts/mine")
    @SaCheckPermission("hr:ess:contract:sign")
    public R<List<HrEmployeeContractVO>> listMyContracts() {
        return R.ok(hrEssService.listMyContracts());
    }

    @GetMapping("/contracts/signatures")
    @SaCheckPermission("hr:ess:contract:sign")
    public R<List<HrContractSignatureVO>> listMySignatures() {
        return R.ok(hrEssService.listMyContractSignatures());
    }

    @SysLog("发起HR电子合同签署")
    @RepeatSubmit
    @PostMapping("/contracts/{contractId}/sign-request")
    @SaCheckPermission("hr:ess:contract:sign")
    public R<Long> requestContractSign(@PathVariable Long contractId,
                                       @RequestBody(required = false) HrContractSignaturePayload payload) {
        return R.ok(hrContractSignatureService.requestSign(contractId, payload));
    }

    @SysLog("撤销HR电子合同签署")
    @RepeatSubmit
    @PostMapping("/contracts/signatures/{id}/cancel")
    @SaCheckPermission("hr:ess:contract:sign")
    public R<Void> cancelContractSign(@PathVariable Long id) {
        hrContractSignatureService.cancel(id);
        return R.ok();
    }

    @SysLog("发送HR劳动合同电子签验证码")
    @RepeatSubmit
    @PostMapping("/contracts/signatures/{id}/send-otp")
    @SaCheckPermission("hr:ess:contract:sign")
    public R<IHrContractSignatureService.HrContractOtpVO> sendContractSignOtp(@PathVariable Long id) {
        return R.ok(hrContractSignatureService.sendSignOtp(id));
    }

    @SysLog("执行HR劳动合同OTP电子签章")
    @RepeatSubmit
    @PostMapping("/contracts/signatures/{id}/esign")
    @SaCheckPermission("hr:ess:contract:sign")
    public R<IHrContractSignatureService.HrContractEsignResultVO> completeContractEsign(
            @PathVariable Long id,
            @RequestBody HrContractEsignRequest request,
            jakarta.servlet.http.HttpServletRequest http) {
        String ip = http == null ? "127.0.0.1" : com.cloudflow.common.core.utils.IpUtils.getIpAddr(http);
        return R.ok(hrContractSignatureService.completeEsignWithOtp(
                id,
                request == null ? null : request.otpCode(),
                request == null ? null : request.coordX(),
                request == null ? null : request.coordY(),
                ip));
    }

    @GetMapping("/contracts/signatures/{id}/pdf")
    @SaCheckPermission("hr:ess:contract:sign")
    public ResponseEntity<byte[]> downloadSignedContractPdf(@PathVariable Long id) {
        byte[] bytes = hrContractSignatureService.renderSignedContractPdf(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"labor-contract-" + id + ".pdf\"");
        return new ResponseEntity<>(bytes, headers, 200);
    }

    public record HrContractEsignRequest(String otpCode, Float coordX, Float coordY) { }

    // ==================== 专项附加扣除申报 ====================

    @GetMapping("/tax-deductions")
    @SaCheckPermission("hr:ess:view")
    public R<List<HrTaxDeductionVO>> listMyTaxDeductions() {
        return R.ok(payrollConfigurationService.employeeDeductionVOs(essSupport.currentEmployeeId()));
    }

    @SysLog("员工自助申报专项附加扣除")
    @RepeatSubmit
    @PostMapping("/tax-deductions")
    @SaCheckPermission("hr:ess:view")
    public R<Long> createMyTaxDeduction(@RequestBody HrTaxDeductionPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_TAX_DEDUCTION", "专项扣除申报内容不能为空");
        }
        payload.setEmployeeId(essSupport.currentEmployeeId());
        return R.ok(payrollConfigurationService.saveMyDeduction(null, payload));
    }

    @SysLog("员工自助修改专项附加扣除")
    @PutMapping("/tax-deductions/{id}")
    @SaCheckPermission("hr:ess:view")
    public R<Void> updateMyTaxDeduction(@PathVariable Long id, @RequestBody HrTaxDeductionPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_TAX_DEDUCTION", "专项扣除申报内容不能为空");
        }
        payload.setEmployeeId(essSupport.currentEmployeeId());
        payrollConfigurationService.saveMyDeduction(id, payload);
        return R.ok();
    }

    @SysLog(value = "上传专项附加扣除证明", logParams = false)
    @RepeatSubmit
    @PostMapping("/tax-deductions/proof")
    @SaCheckPermission("hr:ess:view")
    public R<HrTaxProofUploadVO> uploadTaxProof(@RequestParam("file") MultipartFile file) {
        return R.ok(ruleProofService.uploadTaxProof(file));
    }

    @GetMapping("/tax-deductions/{id}/proof")
    @SaCheckPermission("hr:ess:view")
    public ResponseEntity<byte[]> downloadMyTaxProof(@PathVariable Long id) {
        return payrollConfigurationService.downloadMyTaxProof(id, essSupport::assertOwner);
    }

    // ==================== 员工申诉自助 ====================

    @GetMapping("/grievances")
    @SaCheckPermission("hr:grievance:ess:list")
    public R<PageResult<HrGrievanceVO>> pageMyGrievances(@ModelAttribute HrGrievanceQuery query) {
        return R.ok(grievanceService.page(query, true));
    }

    @GetMapping("/grievances/{id}")
    @SaCheckPermission("hr:grievance:ess:list")
    public R<HrGrievanceDetailVO> getMyGrievance(@PathVariable Long id) {
        return R.ok(grievanceService.detail(id, true));
    }

    @SysLog(value = "员工提交申诉", logParams = false)
    @RepeatSubmit
    @PostMapping("/grievances")
    @SaCheckPermission("hr:grievance:ess:add")
    public R<Long> submitGrievance(@Validated @RequestBody HrGrievanceRequest request) {
        return R.ok(grievanceService.submit(request));
    }

    @SysLog(value = "员工操作本人申诉", logParams = false)
    @RepeatSubmit
    @PostMapping("/grievances/{id}/{action}")
    @SaCheckPermission("hr:grievance:ess:add")
    public R<Void> actionMyGrievance(@PathVariable Long id,
                                     @PathVariable String action,
                                     @Validated @RequestBody HrGrievanceAction request) {
        grievanceService.action(id, action, request, true);
        return R.ok();
    }

    @SysLog(value = "员工上传申诉附件", logParams = false)
    @RepeatSubmit
    @PostMapping("/grievances/files")
    @SaCheckPermission("hr:grievance:ess:add")
    public R<HrGrievanceUploadVO> uploadMyGrievanceFile(@RequestParam("file") MultipartFile file) {
        return R.ok(grievanceService.upload(file, true));
    }

    @GetMapping("/grievances/{id}/files/{fileId}")
    @SaCheckPermission("hr:grievance:ess:list")
    public ResponseEntity<byte[]> downloadMyGrievanceFile(@PathVariable Long id, @PathVariable Long fileId) {
        return grievanceService.download(id, fileId, true);
    }
}
