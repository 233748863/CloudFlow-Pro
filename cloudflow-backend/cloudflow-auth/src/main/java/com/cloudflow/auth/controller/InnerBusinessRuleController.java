package com.cloudflow.auth.controller;

import com.cloudflow.auth.domain.dto.BusinessRuleHitRecordCreateDTO;
import com.cloudflow.auth.domain.dto.RuleEvaluateRequestDTO;
import com.cloudflow.auth.domain.vo.BusinessRuleVO;
import com.cloudflow.auth.domain.vo.PublishedRuleVO;
import com.cloudflow.auth.domain.vo.RuleEvaluateResultVO;
import com.cloudflow.auth.service.IBusinessRuleService;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 统一跨服务业务规则评估与查询接口（替代原 6 个分散的 Inner*RuleController）。
 */
@RestController
@RequestMapping("/inner/auth/rules")
@RequiredArgsConstructor
public class InnerBusinessRuleController {

    private final IBusinessRuleService businessRuleService;

    @PostMapping("/evaluate")
    @RepeatSubmit.Disabled
    @Inner(allowedServices = {"cloudflow-service-oa", "cloudflow-service-hr", "cloudflow-service-crm", "cloudflow-service-workflow"})
    public R<RuleEvaluateResultVO> evaluate(@Valid @RequestBody RuleEvaluateRequestDTO request) {
        return R.ok(businessRuleService.evaluateRule(request));
    }

    @GetMapping("/effective/{ruleCode}")
    @Inner(allowedServices = {"cloudflow-service-oa", "cloudflow-service-hr", "cloudflow-service-crm", "cloudflow-service-workflow"})
    public R<BusinessRuleVO> effective(
            @PathVariable("ruleCode") String ruleCode,
            @RequestParam(value = "module", required = false) String module) {
        return R.ok(businessRuleService.getEffectiveRuleVO(ruleCode, module));
    }

    @PostMapping("/hit-records")
    @RepeatSubmit.Disabled
    @Inner(allowedServices = {"cloudflow-service-oa", "cloudflow-service-hr", "cloudflow-service-crm", "cloudflow-service-workflow"})
    public R<Void> recordHit(@Valid @RequestBody BusinessRuleHitRecordCreateDTO dto) {
        businessRuleService.recordInnerHit(dto);
        return R.ok();
    }

    @GetMapping("/published/hr-advance")
    @Inner(allowedServices = "cloudflow-service-hr")
    public R<List<PublishedRuleVO>> hrAdvancePolicy(@RequestParam("payrollDeduction") boolean payrollDeduction) {
        return R.ok(businessRuleService.getPublishedHrAdvancePolicy(payrollDeduction));
    }
}
