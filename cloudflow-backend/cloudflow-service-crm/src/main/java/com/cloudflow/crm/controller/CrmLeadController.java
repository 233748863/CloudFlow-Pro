package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.excel.importing.ImportEngine;
import com.cloudflow.common.excel.importing.model.ImportTaskVO;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.crm.domain.CrmAssignmentRule;
import com.cloudflow.crm.domain.CrmLead;
import com.cloudflow.crm.domain.dto.CrmAssignmentRuleQueryDTO;
import com.cloudflow.crm.domain.dto.CrmAssignmentRuleSaveDTO;
import com.cloudflow.crm.domain.dto.CrmDuplicateCheckRequest;
import com.cloudflow.crm.domain.dto.CrmLeadActionDTO;
import com.cloudflow.crm.domain.dto.CrmLeadConvertDTO;
import com.cloudflow.crm.domain.dto.CrmLeadQueryDTO;
import com.cloudflow.crm.domain.dto.CrmLeadSaveDTO;
import com.cloudflow.crm.domain.dto.CrmLeadScoreRuleDTO;
import com.cloudflow.crm.domain.vo.CrmAssignmentRuleVO;
import com.cloudflow.crm.domain.vo.CrmDuplicateCheckResultVO;
import com.cloudflow.crm.domain.vo.CrmLeadConvertResultVO;
import com.cloudflow.crm.domain.vo.CrmLeadScoreRuleVO;
import com.cloudflow.crm.domain.vo.CrmLeadSensitiveVO;
import com.cloudflow.crm.domain.vo.CrmLeadVO;
import com.cloudflow.crm.service.ICrmAssignmentRuleService;
import com.cloudflow.crm.service.ICrmLeadService;
import com.cloudflow.crm.service.impl.CrmDuplicateCheckService;
import com.cloudflow.crm.service.impl.CrmLeadQualificationService;
import com.cloudflow.crm.service.impl.CrmLeadScoreService;
import com.cloudflow.crm.service.impl.CrmReferenceService;
import com.cloudflow.crm.service.impl.CrmSensitiveAccessService;
import com.cloudflow.crm.support.CrmControllerConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * CRM 线索、资格评估、线索评分与自动派单规则控制器（合并原 CrmLeadQualificationController、CrmLeadScoreController、CrmAssignmentRuleController）。
 */
@RestController
@SaCheckLogin
@RequiredArgsConstructor
public class CrmLeadController {

    private final ICrmLeadService crmLeadService;
    private final CrmReferenceService references;
    private final CrmLeadQualificationService qualificationService;
    private final CrmLeadScoreService leadScoreService;
    private final ICrmAssignmentRuleService crmAssignmentRuleService;
    private final CrmSensitiveAccessService crmSensitiveAccessService;
    private final CrmDuplicateCheckService duplicateCheckService;
    private final ObjectProvider<ImportEngine> importEngineProvider;

    @GetMapping("/lead/list")
    @SaCheckPermission("crm:lead:list")
    public R<PageResult<CrmLeadVO>> list(CrmLeadQueryDTO query, PageQuery pageQuery) {
        return R.ok(CrmControllerConverter.mapPage(
                crmLeadService.queryPage(query, pageQuery),
                lead -> {
                    CrmLeadVO vo = CrmControllerConverter.toLeadVO(lead);
                    if (vo != null) {
                        vo.setCanViewPlaintext(crmSensitiveAccessService.canRevealLead(vo.getOwnerId()));
                    }
                    return vo;
                }));
    }

    @GetMapping("/lead/{id}")
    @SaCheckPermission("crm:lead:list")
    public R<CrmLeadVO> getInfo(@PathVariable("id") Long id) {
        CrmLead lead = references.lead(id);
        if (lead == null || !Integer.valueOf(0).equals(lead.getDeleted())) {
            return R.fail("线索不存在");
        }
        CrmLeadVO vo = CrmControllerConverter.toLeadVO(lead);
        vo.setCanViewPlaintext(crmSensitiveAccessService.canRevealLead(vo.getOwnerId()));
        return R.ok(vo);
    }

    @GetMapping("/lead/{id}/sensitive")
    @SaCheckPermission("crm:lead:list")
    public R<CrmLeadSensitiveVO> getSensitive(@PathVariable("id") Long id,
                                              @RequestParam(value = "scene", defaultValue = "VIEW") String scene) {
        try {
            return R.ok(crmSensitiveAccessService.revealLeadSensitive(id, scene));
        } catch (IllegalArgumentException e) {
            return R.fail(400, e.getMessage());
        }
    }

    @PostMapping("/lead/duplicate-check")
    @SaCheckPermission("crm:lead:list")
    public R<CrmDuplicateCheckResultVO> duplicateCheck(@RequestBody CrmDuplicateCheckRequest request) {
        return R.ok(duplicateCheckService.check(request));
    }

    @SysLog("新增CRM线索")
    @RepeatSubmit
    @PostMapping("/lead")
    @SaCheckPermission("crm:lead:add")
    public R<Void> add(@RequestBody CrmLeadSaveDTO dto) {
        try {
            return R.result(crmLeadService.createLead(CrmControllerConverter.toLeadEntity(dto)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改CRM线索")
    @PutMapping("/lead")
    @SaCheckPermission("crm:lead:edit")
    public R<Void> edit(@RequestBody CrmLeadSaveDTO dto) {
        try {
            return R.result(crmLeadService.updateLead(CrmControllerConverter.toLeadEntity(dto)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("批量导入CRM线索")
    @RepeatSubmit
    @PostMapping("/lead/import")
    @SaCheckPermission("crm:lead:add")
    public R<ImportTaskVO> importLeads(@RequestParam("file") MultipartFile file) throws IOException {
        ImportEngine engine = importEngineProvider.getIfAvailable();
        if (engine == null) {
            return R.fail("批量导入引擎未启用");
        }
        return R.ok(ImportTaskVO.fromEntity(engine.upload("LEAD", file)));
    }

    @SysLog("CRM线索转客户")
    @RepeatSubmit
    @PostMapping("/lead/convert")
    @SaCheckPermission("crm:lead:convert")
    public R<Long> convert(@RequestBody CrmLeadConvertDTO request) {
        try {
            return R.ok(crmLeadService.convertLead(request));
        } catch (IllegalArgumentException exception) {
            return R.fail(400, exception.getMessage());
        }
    }

    @SysLog("CRM线索转客户")
    @RepeatSubmit
    @PostMapping("/lead/{id}/convert")
    @SaCheckPermission("crm:lead:convert")
    public R<CrmLeadConvertResultVO> convertById(@PathVariable("id") Long id,
                                                 @RequestBody(required = false) CrmLeadConvertDTO request) {
        try {
            CrmLeadConvertDTO payload = request == null ? new CrmLeadConvertDTO() : request;
            payload.setLeadId(id);
            Long customerId = crmLeadService.convertLead(payload);
            CrmLeadConvertResultVO result = new CrmLeadConvertResultVO();
            result.setCustomerId(customerId);
            return R.ok(result);
        } catch (IllegalArgumentException exception) {
            return R.fail(400, exception.getMessage());
        }
    }

    @SysLog("删除CRM线索")
    @DeleteMapping("/lead/{ids}")
    @SaCheckPermission("crm:lead:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        for (Long id : ids) {
            CrmLead lead = references.lead(id);
            DataScopeUtils.assertOwnership(lead, CrmLead::getOwnerId, "线索");
            if (lead.getConvertedCustomerId() != null) {
                throw new IllegalArgumentException("已转化线索须保留来源追溯");
            }
        }
        crmLeadService.removeBatchByIds(ids);
        return R.ok();
    }

    @SysLog("判定线索合格")
    @PostMapping("/lead/{id}/qualify")
    @RepeatSubmit
    @SaCheckPermission("crm:lead:qualify")
    public R<CrmLeadVO> qualify(@PathVariable("id") Long id, @RequestBody CrmLeadActionDTO request) {
        boolean disqualify = request != null && "DISQUALIFY".equalsIgnoreCase(request.getAction());
        String target = disqualify ? "DISQUALIFIED" : "QUALIFIED";
        String explanation = request == null
                ? null
                : (disqualify
                        ? (request.getDisqualifyReason() != null ? request.getDisqualifyReason() : request.getReason())
                        : (request.getComment() != null ? request.getComment() : request.getReason()));
        Integer version = request == null ? null : request.getVersion();
        return R.ok(CrmControllerConverter.toLeadVO(qualificationService.qualify(id, target, explanation, version)));
    }

    @SysLog("判定线索不合格")
    @PostMapping("/lead/{id}/disqualify")
    @RepeatSubmit
    @SaCheckPermission("crm:lead:qualify")
    public R<CrmLeadVO> disqualify(@PathVariable("id") Long id, @RequestBody CrmLeadActionDTO request) {
        String reason = request == null
                ? null
                : (request.getDisqualifyReason() != null ? request.getDisqualifyReason() : request.getReason());
        Integer version = request == null ? null : request.getVersion();
        return R.ok(CrmControllerConverter.toLeadVO(qualificationService.qualify(id, "DISQUALIFIED", reason, version)));
    }

    @SysLog("开始线索资质评估")
    @PostMapping("/lead/{id}/start-qualifying")
    @RepeatSubmit
    @SaCheckPermission("crm:lead:qualify")
    public R<CrmLeadVO> startQualifying(@PathVariable("id") Long id, @RequestBody CrmLeadActionDTO request) {
        String comment = request == null ? null : request.getComment();
        Integer version = request == null ? null : request.getVersion();
        return R.ok(CrmControllerConverter.toLeadVO(qualificationService.qualify(id, "QUALIFYING", comment, version)));
    }

    @SysLog("设置线索退订状态")
    @PostMapping("/lead/{id}/unsubscribe")
    @RepeatSubmit
    @SaCheckPermission("crm:lead:edit")
    public R<Void> unsubscribeLead(@PathVariable("id") Long id, @RequestBody CrmLeadActionDTO request) {
        qualificationService.unsubscribeLead(id, request.getUnsubscribeFlag(), request.getVersion());
        return R.ok();
    }

    @SysLog("设置客户退订状态")
    @PostMapping("/customer/{id}/unsubscribe")
    @RepeatSubmit
    @SaCheckPermission("crm:customer:edit")
    public R<Void> unsubscribeCustomer(@PathVariable("id") Long id, @RequestBody CrmLeadActionDTO request) {
        qualificationService.unsubscribeCustomer(id, request.getUnsubscribeFlag(), request.getVersion());
        return R.ok();
    }

    @GetMapping("/lead-score/rules")
    @SaCheckPermission("crm:lead-score:list")
    public R<List<CrmLeadScoreRuleVO>> scoreRules() {
        return R.ok(CrmControllerConverter.mapList(
                leadScoreService.rules(),
                CrmControllerConverter::toLeadScoreRuleVO));
    }

    @SysLog("保存线索评分规则")
    @PostMapping({"/lead-score/rule", "/lead-score/rules"})
    @RepeatSubmit
    @SaCheckPermission("crm:lead-score:edit")
    public R<CrmLeadScoreRuleVO> saveScoreRule(@RequestBody CrmLeadScoreRuleDTO rule) {
        return R.ok(CrmControllerConverter.toLeadScoreRuleVO(
                leadScoreService.save(CrmControllerConverter.toLeadScoreRuleEntity(rule))));
    }

    @SysLog("修改线索评分规则")
    @PutMapping({"/lead-score/rule", "/lead-score/rules"})
    @SaCheckPermission("crm:lead-score:edit")
    public R<CrmLeadScoreRuleVO> updateScoreRule(@RequestBody CrmLeadScoreRuleDTO rule) {
        return R.ok(CrmControllerConverter.toLeadScoreRuleVO(
                leadScoreService.save(CrmControllerConverter.toLeadScoreRuleEntity(rule))));
    }

    @SysLog("重算线索评分")
    @PostMapping("/lead-score/{leadId}/recalculate")
    @RepeatSubmit
    @SaCheckPermission("crm:lead:score")
    public R<Integer> recalculateScore(@PathVariable("leadId") Long leadId) {
        return R.ok(leadScoreService.recalculate(leadId));
    }

    @SysLog("提交批量线索评分")
    @PostMapping("/lead-score/batch")
    @RepeatSubmit
    @SaCheckPermission("crm:lead:score")
    public R<String> submitScoreBatch(@RequestBody List<Long> leadIds) {
        return R.ok(leadScoreService.submitBatch(leadIds));
    }

    @GetMapping("/assignment-rule/list")
    @SaCheckPermission("crm:assignment-rule:list")
    public R<PageResult<CrmAssignmentRuleVO>> listAssignmentRules(CrmAssignmentRuleQueryDTO query, PageQuery pageQuery) {
        return R.ok(CrmControllerConverter.mapPage(
                crmAssignmentRuleService.queryPage(CrmControllerConverter.toAssignmentRuleQueryEntity(query), pageQuery),
                CrmControllerConverter::toAssignmentRuleVO));
    }

    @GetMapping("/assignment-rule/{id}")
    @SaCheckPermission("crm:assignment-rule:list")
    public R<CrmAssignmentRuleVO> getAssignmentRule(@PathVariable("id") Long id) {
        CrmAssignmentRule rule = crmAssignmentRuleService.getById(id);
        return rule == null || !Integer.valueOf(0).equals(rule.getDeleted())
                ? R.fail("分配规则不存在")
                : R.ok(CrmControllerConverter.toAssignmentRuleVO(rule));
    }

    @SysLog("新增客户分配规则")
    @RepeatSubmit
    @PostMapping("/assignment-rule")
    @SaCheckPermission("crm:assignment-rule:add")
    public R<Void> addAssignmentRule(@RequestBody CrmAssignmentRuleSaveDTO dto) {
        try {
            return R.result(crmAssignmentRuleService.createRule(CrmControllerConverter.toAssignmentRuleEntity(dto)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改客户分配规则")
    @PutMapping("/assignment-rule")
    @SaCheckPermission("crm:assignment-rule:edit")
    public R<Void> editAssignmentRule(@RequestBody CrmAssignmentRuleSaveDTO dto) {
        try {
            return R.result(crmAssignmentRuleService.updateRule(CrmControllerConverter.toAssignmentRuleEntity(dto)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除客户分配规则")
    @DeleteMapping("/assignment-rule/{ids}")
    @SaCheckPermission("crm:assignment-rule:remove")
    public R<Void> removeAssignmentRules(@PathVariable("ids") List<Long> ids) {
        List<CrmAssignmentRule> updates = new ArrayList<>();
        for (Long id : ids) {
            CrmAssignmentRule rule = new CrmAssignmentRule();
            rule.setRuleId(id);
            rule.setDeleted(1);
            updates.add(rule);
        }
        crmAssignmentRuleService.updateBatchById(updates);
        return R.ok();
    }
}
