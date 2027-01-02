package com.cloudflow.oa.finance.controller;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.oa.finance.service.FinAccountingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 供 CRM（回款确认）与 HR（发薪批次）跨模块触发自动会计凭证的内部接口。
 */
@RestController
@RequestMapping("/inner/oa/finance")
@RequiredArgsConstructor
public class InnerOaFinanceAccountingController {

    private final FinAccountingService accountingService;

    @PostMapping("/voucher/auto")
    @Inner(allowedServices = {"cloudflow-service-crm", "cloudflow-service-hr"})
    @RepeatSubmit.Disabled
    public R<FinAccountingService.FinVoucherVO> generateAutoVoucher(
            @RequestBody FinAccountingService.AutoVoucherCommand command) {
        return R.ok(accountingService.generateFromCrossModule(command));
    }
}
