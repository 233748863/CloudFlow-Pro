package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.printing.PrintData;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.hr.service.IHrEssService;
import com.cloudflow.hr.service.impl.HrCertificateServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/inner/hr/print")
@RequiredArgsConstructor
public class HrPrintDataController {

    private final IHrEssService ess;
    private final HrCertificateServiceImpl certificates;

    @GetMapping("/SALARY_SLIP/{id}")
    @Inner(allowedServices = "cloudflow-auth")
    @SaCheckPermission("hr:ess:slip:view")
    @RepeatSubmit.Disabled
    @SysLog(value = "读取本人工资条打印数据", logParams = false)
    public R<PrintData> salary(@PathVariable Long id) {
        requireContext();
        return R.ok(ess.getMySalarySlipPrintData(id));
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
