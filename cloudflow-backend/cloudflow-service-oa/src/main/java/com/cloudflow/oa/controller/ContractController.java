package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.esign.EsignVerificationResult;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.OaContract;
import com.cloudflow.oa.domain.OaContractAmountThreshold;
import com.cloudflow.oa.domain.OaContractFulfilmentTerm;
import com.cloudflow.oa.domain.OaContractTemplate;
import com.cloudflow.oa.domain.OaContractTemplateTerm;
import com.cloudflow.oa.domain.dto.ContractAmountThresholdRequest;
import com.cloudflow.oa.domain.dto.ContractFulfilmentTermRequest;
import com.cloudflow.oa.domain.dto.ContractPortalSelectionRequest;
import com.cloudflow.oa.domain.dto.ContractRequest;
import com.cloudflow.oa.domain.dto.ContractSignDTO;
import com.cloudflow.oa.domain.dto.ContractStartDateDTO;
import com.cloudflow.oa.domain.dto.ContractTemplateRenderRequest;
import com.cloudflow.oa.domain.dto.ContractTemplateRequest;
import com.cloudflow.oa.domain.dto.ContractTemplateTermRequest;
import com.cloudflow.oa.domain.dto.ContractTermConfirmDTO;
import com.cloudflow.oa.domain.vo.ContractAmountThresholdVO;
import com.cloudflow.oa.domain.vo.ContractDrawerVO;
import com.cloudflow.oa.domain.vo.ContractFulfilmentTermVO;
import com.cloudflow.oa.domain.vo.ContractPortalPublicationVO;
import com.cloudflow.oa.domain.vo.ContractTemplateTermVO;
import com.cloudflow.oa.domain.vo.ContractTemplateVO;
import com.cloudflow.oa.domain.vo.ContractVO;
import com.cloudflow.oa.domain.vo.OaContractPerformanceView;
import com.cloudflow.oa.domain.vo.RiskAlertVO;
import com.cloudflow.oa.domain.vo.TraceEventVO;
import com.cloudflow.oa.service.IOaContractAmountThresholdService;
import com.cloudflow.oa.service.IOaContractService;
import com.cloudflow.oa.service.IOaContractTemplateService;
import com.cloudflow.oa.service.impl.ContractPortalPublicationService;
import com.cloudflow.oa.service.impl.OaClientIpResolver;
import com.cloudflow.oa.service.impl.OaContractEsignService;
import com.cloudflow.oa.service.impl.OaContractFulfilmentService;
import com.cloudflow.oa.service.impl.OaContractPerformanceService;
import com.cloudflow.oa.service.impl.OaContractTermTemplateService;
import com.cloudflow.oa.service.impl.OaPrivateFileStorageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 合同台账、履约条款、业绩确认、门户公开、合同模板与金额阈值统一控制器。
 */
@RestController
@RequestMapping("/contract")
@RequiredArgsConstructor
public class ContractController {

    private final IOaContractService oaContractService;
    private final OaContractFulfilmentService fulfilmentService;
    private final OaContractTermTemplateService termTemplateService;
    private final OaContractPerformanceService performanceService;
    private final ContractPortalPublicationService portalPublicationService;
    private final IOaContractTemplateService oaContractTemplateService;
    private final IOaContractAmountThresholdService oaContractAmountThresholdService;
    private final OaContractEsignService contractEsignService;

    @GetMapping("/list")
    @SaCheckPermission("oa:contract:list")
    public R<PageResult<ContractVO>> list(ContractRequest query, PageQuery pageQuery) {
        return R.ok(oaContractService.queryPage(query == null ? new OaContract() : query.toEntity(), pageQuery));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("oa:contract:list")
    public R<ContractVO> getInfo(@PathVariable("id") Long id) {
        try {
            return R.ok(oaContractService.getContractInfo(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/{id}/drawer")
    @SaCheckPermission("oa:contract:list")
    public R<ContractDrawerVO> drawer(@PathVariable("id") Long id) {
        try {
            ContractDrawerVO drawer = new ContractDrawerVO();
            drawer.setContract(oaContractService.getContractInfo(id));
            drawer.setFulfilmentTerms(fulfilmentService.terms(id).stream().map(ContractFulfilmentTermVO::from).toList());
            drawer.setTimeline(oaContractService.listTimeline(id).stream().map(TraceEventVO::from).toList());
            drawer.setRisks(oaContractService.listRisks(id).stream().map(RiskAlertVO::from).toList());
            try {
                drawer.setPerformance(performanceService.read(id));
            } catch (IllegalArgumentException ignored) {
                drawer.setPerformance(null);
            }
            if (StpUtil.hasPermission("oa:contract:edit")) {
                try {
                    drawer.setPortalPublication(portalPublicationService.read(id));
                } catch (ServiceException ignored) {
                    drawer.setPortalPublication(null);
                }
            }
            return R.ok(drawer);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("新增合同")
    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("oa:contract:add")
    public R<Long> add(@RequestBody ContractRequest contract) {
        try {
            return R.ok(oaContractService.createContract(
                    contract == null ? null : contract.toEntity(),
                    contract == null ? null : contract.getSourceVersion(),
                    contract == null ? null : contract.getOpportunityVersion()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改合同")
    @PutMapping
    @SaCheckPermission("oa:contract:edit")
    public R<Void> edit(@RequestBody ContractRequest contract) {
        try {
            return R.result(oaContractService.updateContract(contract == null ? null : contract.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除合同")
    @DeleteMapping("/{ids}")
    @SaCheckPermission("oa:contract:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        try {
            return R.result(oaContractService.removeContracts(ids));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("提交合同审批")
    @RepeatSubmit
    @PostMapping("/submit/{id}")
    @SaCheckPermission("oa:contract:submit")
    public R<Void> submit(@PathVariable("id") Long id) {
        try {
            return R.result(oaContractService.submitContract(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("取消合同")
    @PutMapping("/cancel/{id}")
    @SaCheckPermission("oa:contract:cancel")
    public R<Void> cancel(@PathVariable("id") Long id) {
        try {
            return R.result(oaContractService.cancelContract(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("绑定合同用印")
    @PutMapping("/{id}/link-seal/{sealApplicationId}")
    @SaCheckPermission("oa:contract:link-seal")
    public R<Void> linkSeal(@PathVariable("id") Long id,
                            @PathVariable("sealApplicationId") Long sealApplicationId) {
        try {
            return R.result(oaContractService.linkSeal(id, sealApplicationId));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/{id}/timeline")
    @SaCheckPermission("oa:contract:list")
    public R<List<TraceEventVO>> timeline(@PathVariable("id") Long id) {
        try {
            return R.ok(oaContractService.listTimeline(id).stream().map(TraceEventVO::from).toList());
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/{id}/risks")
    @SaCheckPermission("oa:contract:list")
    public R<List<RiskAlertVO>> risks(@PathVariable("id") Long id) {
        try {
            return R.ok(oaContractService.listRisks(id).stream().map(RiskAlertVO::from).toList());
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 合同履约条款与签署留痕 ====================

    @PostMapping(value = "/terms/{id}/evidence", consumes = "multipart/form-data")
    @SaCheckPermission("oa:contract-term:confirm")
    @RepeatSubmit
    @SysLog("上传合同履约证据")
    public R<OaPrivateFileStorageService.UploadedFile> uploadEvidence(@PathVariable("id") Long id,
                                                                      @RequestParam("file") MultipartFile file) {
        return R.ok(fulfilmentService.uploadEvidence(id, file));
    }

    @GetMapping("/terms/{id}/evidence")
    @SaCheckPermission("oa:contract:list")
    public ResponseEntity<byte[]> downloadEvidence(@PathVariable("id") Long id) {
        return fulfilmentService.downloadEvidence(id);
    }

    @PostMapping(value = "/{id}/signed-file", consumes = "multipart/form-data")
    @SaCheckPermission("oa:contract:sign")
    @RepeatSubmit
    @SysLog("上传合同签署文件")
    public R<OaPrivateFileStorageService.UploadedFile> uploadSignedFile(@PathVariable("id") Long id,
                                                                        @RequestParam("file") MultipartFile file) {
        return R.ok(fulfilmentService.uploadSignedFile(id, file));
    }

    @GetMapping("/{id}/signed-file")
    @SaCheckPermission("oa:contract:list")
    public ResponseEntity<byte[]> downloadSignedFile(@PathVariable("id") Long id) {
        return fulfilmentService.downloadSignedFile(id);
    }

    @GetMapping({"/{id}/terms", "/{id}/fulfilment/terms"})
    @SaCheckPermission("oa:contract:list")
    public R<List<ContractFulfilmentTermVO>> terms(@PathVariable("id") Long id) {
        return R.ok(fulfilmentService.terms(id).stream().map(ContractFulfilmentTermVO::from).toList());
    }

    @PostMapping("/terms")
    @SaCheckPermission("oa:contract-term:edit")
    @RepeatSubmit
    @SysLog("保存合同履约条款")
    public R<Long> saveTerm(@RequestBody ContractFulfilmentTermRequest term) {
        return R.ok(fulfilmentService.saveTerm(term == null ? null : term.toEntity()));
    }

    @PostMapping("/{contractId}/fulfilment/terms")
    @SaCheckPermission("oa:contract-term:edit")
    @RepeatSubmit
    @SysLog("保存合同履约条款")
    public R<Long> saveFulfilmentTerm(@PathVariable("contractId") Long contractId,
                                      @RequestBody ContractFulfilmentTermRequest term) {
        OaContractFulfilmentTerm entity = term == null ? new OaContractFulfilmentTerm() : term.toEntity();
        entity.setContractId(contractId);
        return R.ok(fulfilmentService.saveTerm(entity));
    }

    @DeleteMapping("/terms/{id}")
    @SaCheckPermission("oa:contract-term:edit")
    @SysLog("删除合同履约条款")
    public R<Void> removeTerm(@PathVariable("id") Long id) {
        fulfilmentService.removeTerm(id);
        return R.ok();
    }

    @PostMapping("/terms/{id}/confirm")
    @SaCheckPermission("oa:contract-term:confirm")
    @RepeatSubmit
    @SysLog("确认合同条款履约")
    public R<Void> confirmTerm(@PathVariable("id") Long id, @RequestBody ContractTermConfirmDTO request) {
        fulfilmentService.confirmTerm(id, request);
        return R.ok();
    }

    @PostMapping("/{contractId}/fulfilment/terms/{id}/complete")
    @SaCheckPermission("oa:contract-term:confirm")
    @RepeatSubmit
    @SysLog("确认合同条款履约")
    public R<Void> completeFulfilmentTerm(@PathVariable("contractId") Long contractId,
                                          @PathVariable("id") Long id,
                                          @RequestBody(required = false) ContractTermConfirmDTO request) {
        fulfilmentService.confirmTerm(id, request == null ? new ContractTermConfirmDTO() : request);
        return R.ok();
    }

    @PostMapping("/terms/{id}/waive")
    @SaCheckPermission("oa:contract-term:waive")
    @RepeatSubmit
    @SysLog("豁免合同履约条款")
    public R<Void> waiveTerm(@PathVariable("id") Long id, @RequestBody ContractTermConfirmDTO request) {
        fulfilmentService.waiveTerm(id, request);
        return R.ok();
    }

    @PostMapping("/{id}/sign")
    @SaCheckPermission("oa:contract:sign")
    @RepeatSubmit
    @SysLog("合同签署留痕")
    public R<OaClientIpResolver.Resolution> sign(@PathVariable("id") Long id,
                                                 @RequestBody ContractSignDTO request,
                                                 HttpServletRequest http) {
        return R.ok(fulfilmentService.sign(id, request, http));
    }

    @PostMapping("/{id}/esign/send-otp")
    @SaCheckPermission("oa:contract:sign")
    @RepeatSubmit
    @SysLog("发送合同电子签验证码")
    public R<OaContractEsignService.OtpDispatchVO> sendEsignOtp(@PathVariable("id") Long id,
                                                                @RequestBody EsignOtpRequest request) {
        return R.ok(contractEsignService.sendOtp(id, request == null ? null : request.contact()));
    }

    @PostMapping("/{id}/esign/sign")
    @SaCheckPermission("oa:contract:sign")
    @RepeatSubmit
    @SysLog("执行合同原生电子签章")
    public R<OaContractEsignService.ContractEsignSummaryVO> executeEsign(
            @PathVariable("id") Long id,
            @RequestBody OaContractEsignService.ContractEsignRequest request,
            HttpServletRequest http) {
        return R.ok(contractEsignService.executeEsign(id, request, http));
    }

    @GetMapping("/{id}/esign/verify")
    @SaCheckPermission("oa:contract:list")
    public R<EsignVerificationResult> verifyEsign(@PathVariable("id") Long id) {
        return R.ok(contractEsignService.verifyEsign(id));
    }

    public record EsignOtpRequest(String contact) { }

    @GetMapping("/templates/{id}/terms")
    @SaCheckPermission("oa:contract-template:list")
    public R<List<ContractTemplateTermVO>> templateTerms(@PathVariable("id") Long id) {
        return R.ok(termTemplateService.terms(id).stream().map(ContractTemplateTermVO::from).toList());
    }

    @PostMapping("/templates/{id}/terms")
    @SaCheckPermission("oa:contract-template:edit")
    @RepeatSubmit
    @SysLog("保存合同模板条款")
    public R<Void> saveTemplateTerms(@PathVariable("id") Long id,
                                     @RequestBody List<ContractTemplateTermRequest> terms) {
        List<OaContractTemplateTerm> entities = terms == null
                ? null
                : terms.stream().map(ContractTemplateTermRequest::toEntity).toList();
        termTemplateService.saveTerms(id, entities);
        return R.ok();
    }

    @PostMapping("/{id}/template/{templateId}")
    @SaCheckPermission("oa:contract-term:edit")
    @RepeatSubmit
    @SysLog("合同应用履约模板")
    public R<Void> applyTemplate(@PathVariable("id") Long id, @PathVariable("templateId") Long templateId) {
        termTemplateService.applyTemplate(id, templateId);
        return R.ok();
    }

    @PostMapping("/{id}/save-template/{templateId}")
    @SaCheckPermission("oa:contract-template:edit")
    @RepeatSubmit
    @SysLog("合同条款另存模板")
    public R<Void> saveFromContract(@PathVariable("id") Long id, @PathVariable("templateId") Long templateId) {
        termTemplateService.saveFromContract(id, templateId);
        return R.ok();
    }

    // ==================== 合同销售业绩与开始日期 ====================

    @GetMapping("/{id}/performance")
    @SaCheckPermission("oa:contract:list")
    public R<OaContractPerformanceView> performance(@PathVariable("id") Long id) {
        try {
            return R.ok(performanceService.read(id));
        } catch (IllegalArgumentException failure) {
            return R.fail(failure.getMessage());
        }
    }

    @SysLog("补齐合同开始日期")
    @RepeatSubmit
    @PutMapping("/{id}/start-date")
    @SaCheckPermission("oa:contract:edit")
    public R<OaContractPerformanceView> completeStartDate(@PathVariable("id") Long id,
                                                          @RequestBody ContractStartDateDTO request) {
        try {
            return R.ok(performanceService.completeStartDate(id, request));
        } catch (IllegalArgumentException failure) {
            return R.fail(failure.getMessage());
        }
    }

    // ==================== 客户门户公开范围 ====================

    @GetMapping("/{id}/portal-publication")
    @SaCheckPermission("oa:contract:edit")
    public R<ContractPortalPublicationVO> readPortalPublication(@PathVariable("id") Long id,
                                                                HttpServletRequest request) {
        requireNoQuery(request);
        return R.ok(portalPublicationService.read(id));
    }

    @PutMapping("/{id}/portal-publication")
    @SaCheckPermission("oa:contract:edit")
    @RepeatSubmit
    @SysLog("维护客户合同公开范围")
    public R<ContractPortalPublicationVO> savePortalPublication(@PathVariable("id") Long id,
                                                                @RequestBody @Valid ContractPortalSelectionRequest selection,
                                                                HttpServletRequest request) {
        requireNoQuery(request);
        return R.ok(portalPublicationService.save(id, selection));
    }

    // ==================== 合同模板 ====================

    @GetMapping({"/template/page", "/template/list"})
    @SaCheckPermission("oa:contract:list")
    public R<Page<ContractTemplateVO>> templatePage(@RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String category,
                                                    @RequestParam(required = false) String status,
                                                    @RequestParam(defaultValue = "1") Integer pageNum,
                                                    @RequestParam(defaultValue = "10") Integer pageSize) {
        return R.ok(oaContractTemplateService.page(keyword, category, status, pageNum, pageSize));
    }

    @GetMapping("/template/active")
    @SaCheckPermission("oa:contract:add")
    public R<List<ContractTemplateVO>> listActiveTemplates(@RequestParam(required = false) String category) {
        return R.ok(oaContractTemplateService.listActive(category));
    }

    @GetMapping("/template/{id}")
    @SaCheckPermission("oa:contract:list")
    public R<ContractTemplateVO> getTemplateInfo(@PathVariable("id") Long id) {
        return R.ok(oaContractTemplateService.getById(id));
    }

    @SysLog("新增合同模板")
    @RepeatSubmit
    @PostMapping("/template")
    @SaCheckPermission("oa:contract:add")
    public R<Void> addTemplate(@RequestBody ContractTemplateRequest template) {
        try {
            return oaContractTemplateService.save(template == null ? null : template.toEntity()) ? R.ok() : R.fail("新增失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改合同模板")
    @PutMapping("/template")
    @SaCheckPermission("oa:contract:edit")
    public R<Void> editTemplate(@RequestBody ContractTemplateRequest template) {
        try {
            return oaContractTemplateService.update(template == null ? null : template.toEntity()) ? R.ok() : R.fail("更新失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除合同模板")
    @DeleteMapping("/template/{id}")
    @SaCheckPermission("oa:contract:remove")
    public R<Void> removeTemplate(@PathVariable("id") Long id) {
        return oaContractTemplateService.remove(id) ? R.ok() : R.fail("删除失败");
    }

    @PostMapping("/template/{id}/render")
    @RepeatSubmit.Disabled
    @SaCheckPermission("oa:contract:add")
    public R<String> renderTemplate(@PathVariable("id") Long id,
                                    @RequestBody(required = false) ContractTemplateRenderRequest request) {
        return R.ok(oaContractTemplateService.renderContent(id, request));
    }

    // ==================== 合同金额审批阈值 ====================

    @GetMapping({"/threshold/page", "/threshold/list"})
    @SaCheckPermission("oa:contract:threshold:list")
    public R<Page<ContractAmountThresholdVO>> thresholdPage(@RequestParam(required = false) String keyword,
                                                            @RequestParam(required = false) String businessUnit,
                                                            @RequestParam(required = false) String amountTier,
                                                            @RequestParam(required = false) String status,
                                                            @RequestParam(defaultValue = "1") Integer pageNum,
                                                            @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<OaContractAmountThreshold> source = oaContractAmountThresholdService.page(
                keyword, businessUnit, amountTier, status, pageNum, pageSize);
        return R.ok(convertPage(source, source.getRecords().stream().map(ContractAmountThresholdVO::from).toList()));
    }

    @GetMapping("/threshold/active")
    @SaCheckPermission("oa:contract:threshold:list")
    public R<List<ContractAmountThresholdVO>> listActiveThresholds() {
        return R.ok(oaContractAmountThresholdService.listActive().stream().map(ContractAmountThresholdVO::from).toList());
    }

    @GetMapping("/threshold/{id}")
    @SaCheckPermission("oa:contract:threshold:list")
    public R<ContractAmountThresholdVO> getThresholdInfo(@PathVariable("id") Long id) {
        return R.ok(ContractAmountThresholdVO.from(oaContractAmountThresholdService.getById(id)));
    }

    @SysLog("新增合同金额阈值")
    @RepeatSubmit
    @PostMapping("/threshold")
    @SaCheckPermission("oa:contract:threshold:add")
    public R<Void> addThreshold(@RequestBody ContractAmountThresholdRequest threshold) {
        try {
            return oaContractAmountThresholdService.save(threshold == null ? null : threshold.toEntity()) ? R.ok() : R.fail("新增失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改合同金额阈值")
    @PutMapping("/threshold")
    @SaCheckPermission("oa:contract:threshold:edit")
    public R<Void> editThreshold(@RequestBody ContractAmountThresholdRequest threshold) {
        try {
            return oaContractAmountThresholdService.update(threshold == null ? null : threshold.toEntity()) ? R.ok() : R.fail("更新失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除合同金额阈值")
    @DeleteMapping("/threshold/{id}")
    @SaCheckPermission("oa:contract:threshold:remove")
    public R<Void> removeThreshold(@PathVariable("id") Long id) {
        return oaContractAmountThresholdService.remove(id) ? R.ok() : R.fail("删除失败");
    }

    private static void requireNoQuery(HttpServletRequest request) {
        if (!request.getParameterMap().isEmpty()) {
            throw new ServiceException("请求包含不允许的查询条件", 400);
        }
    }

    private static <T> Page<T> convertPage(Page<?> source, List<T> records) {
        Page<T> target = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        target.setRecords(records);
        return target;
    }
}
