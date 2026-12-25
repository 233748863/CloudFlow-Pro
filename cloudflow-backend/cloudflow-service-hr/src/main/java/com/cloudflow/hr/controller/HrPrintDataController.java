package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.printing.PrintData;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.hr.domain.entity.HrSalarySlip;
import com.cloudflow.hr.service.IHrEssService;
import com.cloudflow.hr.service.impl.HrCertificateServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/inner/hr/print")
@RequiredArgsConstructor
public class HrPrintDataController {

    private static final Set<String> DISPLAY_COMPONENT_TYPES = Set.of("EARNING", "DEDUCTION");
    private static final Set<String> DISPLAY_COMPONENT_FIELDS = Set.of("type", "name", "salaryComponentName", "amount");

    private final IHrEssService ess;
    private final HrCertificateServiceImpl certificates;

    @GetMapping("/SALARY_SLIP/{id}")
    @Inner(allowedServices = "cloudflow-auth")
    @SaCheckPermission("hr:ess:slip:view")
    @RepeatSubmit.Disabled
    @SysLog(value = "读取本人工资条打印数据", logParams = false)
    public R<PrintData> salary(@PathVariable Long id) {
        requireContext();
        HrSalarySlip slip = ess.getMySalarySlip(id);
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("id", slip.getId());
        values.put("employeeId", slip.getEmployeeId());
        values.put("batchId", slip.getBatchId());
        values.put("periodMonth", slip.getPeriodMonth());
        values.put("grossTotal", slip.getGrossTotal());
        values.put("deductionTotal", slip.getDeductionTotal());
        values.put("netTotal", slip.getNetTotal());
        values.put("taxAmount", slip.getTaxAmount());
        values.put("benefitAmount", slip.getBenefitAmount());
        values.put("payDate", slip.getPayDate());
        values.put("status", slip.getStatus());
        values.put("employeeConfirmed", slip.getEmployeeConfirmed());
        values.put("confirmedTime", slip.getConfirmedTime());

        List<Map<String, Object>> components = new ArrayList<>();
        if (slip.getComponents() != null) {
            for (Map<String, Object> item : slip.getComponents()) {
                if (!DISPLAY_COMPONENT_TYPES.contains(String.valueOf(item.get("type")))) {
                    continue;
                }
                Map<String, Object> display = new LinkedHashMap<>(item);
                display.keySet().retainAll(DISPLAY_COMPONENT_FIELDS);
                components.add(display);
            }
        }
        values.put("components", components);
        return R.ok(new PrintData(UserContext.getTenantId(), "SALARY_SLIP", id.toString(), null, null, values));
    }

    @GetMapping("/CERTIFICATE/{id}")
    @Inner(allowedServices = "cloudflow-auth")
    @SaCheckPermission("hr:ess:cert:view")
    @RepeatSubmit.Disabled
    @SysLog(value = "读取本人证明打印数据", logParams = false)
    public R<PrintData> certificate(@PathVariable Long id) {
        requireContext();
        return R.ok(certificates.printData(id));
    }

    private void requireContext() {
        if (UserContext.getTenantId() == null || UserContext.getUserId() == null) {
            throw new ServiceException("缺少当前用户或租户", 403);
        }
    }
}
