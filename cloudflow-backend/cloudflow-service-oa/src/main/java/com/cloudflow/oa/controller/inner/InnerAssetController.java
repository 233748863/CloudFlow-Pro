package com.cloudflow.oa.controller.inner;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.oa.domain.dto.OaAssetReturnReminderRequest;
import com.cloudflow.oa.domain.vo.OaAssetReturnReminder;
import com.cloudflow.oa.domain.vo.OaEmployeeAssetDisposition;
import com.cloudflow.oa.domain.vo.OaEmployeeAssetRecovery;
import com.cloudflow.oa.service.impl.OaAssetReturnReminderService;
import com.cloudflow.oa.service.impl.OaEmployeeAssetDispositionService;
import com.cloudflow.oa.service.impl.OaEmployeeAssetRecoveryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * OA 内部资产接口（供 HR 离职交接与回收调用）
 */
@RestController
@RequestMapping("/inner/oa/asset")
@RequiredArgsConstructor
public class InnerAssetController {

    private final OaEmployeeAssetDispositionService dispositionService;
    private final OaEmployeeAssetRecoveryService recoveryService;
    private final OaAssetReturnReminderService reminderService;

    @GetMapping("/employee-disposition")
    @Inner(allowedServices = "cloudflow-service-hr")
    public R<OaEmployeeAssetDisposition> inspect(@RequestParam Long employeeId, @RequestParam Long assetId) {
        return R.ok(dispositionService.inspect(employeeId, assetId));
    }

    @GetMapping("/return-reminder")
    @Inner(allowedServices = "cloudflow-service-hr")
    public R<OaAssetReturnReminder> reminder(@RequestParam Long employeeId, @RequestParam Long userId,
            @RequestParam Long settlementId, @RequestParam Long assetId) {
        return R.ok(reminderService.inspect(employeeId, userId, settlementId, assetId));
    }

    @PostMapping("/return-reminder")
    @Inner(allowedServices = "cloudflow-service-hr")
    @RepeatSubmit.Disabled
    @SysLog(value = "发送离职资产归还提醒", logParams = false)
    public R<OaAssetReturnReminder> sendReminder(@Valid @RequestBody OaAssetReturnReminderRequest input) {
        return R.ok(reminderService.send(input));
    }

    @GetMapping("/employee-recovery")
    @Inner(allowedServices = "cloudflow-service-hr")
    public R<OaEmployeeAssetRecovery> outstanding(@RequestParam Long employeeId) {
        return R.ok(recoveryService.outstanding(employeeId));
    }
}
