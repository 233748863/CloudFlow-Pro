package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.BusinessRule;
import com.cloudflow.auth.domain.dto.BusinessRuleHitRecordCreateDTO;
import com.cloudflow.auth.domain.dto.BusinessRuleSaveDTO;
import com.cloudflow.auth.domain.dto.RuleEvaluateRequestDTO;
import com.cloudflow.auth.domain.vo.BusinessRuleHitRecordVO;
import com.cloudflow.auth.domain.vo.BusinessRuleVO;
import com.cloudflow.auth.domain.vo.BusinessRuleVersionVO;
import com.cloudflow.auth.domain.vo.RuleEvaluateResultVO;
import com.cloudflow.auth.service.IBusinessRuleService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 业务规则管理控制器。
 */
@RestController
@RequestMapping("/system/rules")
@RequiredArgsConstructor
public class BusinessRuleController {

    private final IBusinessRuleService businessRuleService;

    @GetMapping({"", "/list"})
    @SaCheckPermission("system:rule:list")
    public R<PageResult<BusinessRuleVO>> list(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String ruleCode,
            @RequestParam(required = false) Integer enabled,
            PageQuery pageQuery) {
        return R.ok(businessRuleService.selectRulePage(module, ruleCode, enabled, pageQuery));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("system:rule:list")
    public R<BusinessRuleVO> getInfo(@PathVariable("id") Long id) {
        return R.ok(businessRuleService.selectRuleVOById(id));
    }

    @GetMapping("/effective/{ruleCode}")
    @SaCheckPermission("system:rule:list")
    public R<BusinessRuleVO> getEffectiveRule(@PathVariable("ruleCode") String ruleCode) {
        return R.ok(businessRuleService.getEffectiveRuleVO(ruleCode, null));
    }

    @PostMapping
    @RepeatSubmit
    @SaCheckPermission("system:rule:edit")
    public R<Void> add(@Valid @RequestBody BusinessRuleSaveDTO dto) {
        try {
            return R.result(businessRuleService.createRule(toEntity(dto)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/draft")
    @RepeatSubmit
    @SaCheckPermission("system:rule:edit")
    public R<BusinessRuleVersionVO> draft(@Valid @RequestBody BusinessRuleSaveDTO dto) {
        try {
            return R.ok(businessRuleService.createDraftVO(toEntity(dto)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/versions/{versionId}/publish")
    @RepeatSubmit
    @SaCheckPermission("system:rule:publish")
    public R<Void> publish(@PathVariable("versionId") Long versionId) {
        try {
            return R.result(businessRuleService.publishVersion(versionId));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/{ruleId}/rollback/{versionId}")
    @RepeatSubmit
    @SaCheckPermission("system:rule:rollback")
    public R<Void> rollback(@PathVariable("ruleId") Long ruleId, @PathVariable("versionId") Long versionId) {
        try {
            return R.result(businessRuleService.rollbackToVersion(ruleId, versionId));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/versions")
    @SaCheckPermission("system:rule:list")
    public R<PageResult<BusinessRuleVersionVO>> versions(
            @RequestParam(required = false) Long ruleId,
            @RequestParam(required = false) String ruleCode,
            @RequestParam(required = false) String status,
            PageQuery pageQuery) {
        try {
            return R.ok(businessRuleService.selectVersionPage(ruleId, ruleCode, status, pageQuery));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/hit-records")
    @SaCheckPermission("system:rule:list")
    public R<PageResult<BusinessRuleHitRecordVO>> hitRecords(
            @RequestParam(required = false) String ruleCode,
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) String hitResult,
            @RequestParam(defaultValue = "false") boolean deduplicate,
            PageQuery pageQuery) {
        return R.ok(businessRuleService.selectHitRecordPage(ruleCode, businessType, hitResult, deduplicate, pageQuery));
    }

    @PostMapping("/hit-records")
    @RepeatSubmit.Disabled
    @SaCheckPermission("system:rule:edit")
    public R<Void> recordHit(@Valid @RequestBody BusinessRuleHitRecordCreateDTO dto) {
        businessRuleService.recordInnerHit(dto);
        return R.ok();
    }

    @PostMapping("/evaluate")
    @RepeatSubmit.Disabled
    @SaCheckPermission("system:rule:list")
    public R<RuleEvaluateResultVO> evaluate(@Valid @RequestBody RuleEvaluateRequestDTO dto) {
        if (dto.getRecordHit() == null) {
            dto.setRecordHit(Boolean.FALSE);
        }
        return R.ok(businessRuleService.evaluateRule(dto));
    }

    @PutMapping("/{id}/enabled")
    @SaCheckPermission("system:rule:enabled")
    public R<Void> setEnabled(@PathVariable("id") Long id, @RequestParam("enabled") Integer enabled) {
        try {
            return R.result(businessRuleService.setEnabled(id, enabled));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    private BusinessRule toEntity(BusinessRuleSaveDTO dto) {
        BusinessRule rule = new BusinessRule();
        rule.setId(dto.getId());
        rule.setRuleCode(dto.getRuleCode());
        rule.setRuleName(dto.getRuleName());
        rule.setModule(dto.getModule());
        rule.setThresholdValue(dto.getThresholdValue());
        rule.setEffect(dto.getEffect());
        rule.setEnabled(dto.getEnabled());
        rule.setPriority(dto.getPriority());
        rule.setRemark(dto.getRemark());
        rule.setConditionExpression(dto.getConditionExpression());
        return rule;
    }
}
