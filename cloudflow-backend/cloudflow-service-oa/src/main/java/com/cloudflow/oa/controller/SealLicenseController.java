package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.OaLicense;
import com.cloudflow.oa.domain.OaLicenseBorrow;
import com.cloudflow.oa.domain.OaLicenseRenewal;
import com.cloudflow.oa.domain.OaSeal;
import com.cloudflow.oa.domain.OaSealApplication;
import com.cloudflow.oa.domain.OaSealRenewal;
import com.cloudflow.oa.domain.dto.LicenseBorrowRequest;
import com.cloudflow.oa.domain.dto.LicenseRenewalRequest;
import com.cloudflow.oa.domain.dto.LicenseRequest;
import com.cloudflow.oa.domain.dto.OaBorrowActionDTO;
import com.cloudflow.oa.domain.dto.OaBorrowManagementStatsDTO;
import com.cloudflow.oa.domain.dto.OaBorrowManagementSummaryDTO;
import com.cloudflow.oa.domain.dto.SealApplicationRequest;
import com.cloudflow.oa.domain.dto.SealRenewalRequest;
import com.cloudflow.oa.domain.dto.SealRequest;
import com.cloudflow.oa.domain.vo.BorrowReminderLogVO;
import com.cloudflow.oa.domain.vo.LicenseBorrowVO;
import com.cloudflow.oa.domain.vo.LicenseExpiryReminderLogVO;
import com.cloudflow.oa.domain.vo.LicenseHandoverLogVO;
import com.cloudflow.oa.domain.vo.LicenseRenewalVO;
import com.cloudflow.oa.domain.vo.LicenseVO;
import com.cloudflow.oa.domain.vo.SealApplicationVO;
import com.cloudflow.oa.domain.vo.SealExpiryReminderLogVO;
import com.cloudflow.oa.domain.vo.SealHandoverLogVO;
import com.cloudflow.oa.domain.vo.SealRenewalVO;
import com.cloudflow.oa.domain.vo.SealVO;
import com.cloudflow.oa.service.IOaBorrowManagementService;
import com.cloudflow.oa.service.IOaLicenseBorrowService;
import com.cloudflow.oa.service.IOaLicenseRenewalService;
import com.cloudflow.oa.service.IOaLicenseService;
import com.cloudflow.oa.service.IOaSealApplicationService;
import com.cloudflow.oa.service.IOaSealRenewalService;
import com.cloudflow.oa.service.IOaSealService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.function.Function;

/**
 * 印章、证照与借还聚合统一控制器
 */
@RestController
@RequiredArgsConstructor
public class SealLicenseController {

    private final IOaSealService oaSealService;
    private final IOaSealApplicationService oaSealApplicationService;
    private final IOaSealRenewalService oaSealRenewalService;
    private final IOaLicenseService oaLicenseService;
    private final IOaLicenseBorrowService oaLicenseBorrowService;
    private final IOaLicenseRenewalService oaLicenseRenewalService;
    private final IOaBorrowManagementService oaBorrowManagementService;

    // ==================== 印章台账 ====================

    @GetMapping("/seal/list")
    @SaCheckPermission("oa:seal:list")
    public R<PageResult<SealVO>> listSeals(SealRequest query, PageQuery pageQuery) {
        OaSeal entity = query == null ? new OaSeal() : query.toEntity();
        return R.ok(mapPageResult(oaSealService.queryPage(entity, pageQuery), SealVO::from));
    }

    @GetMapping("/seal/available")
    @SaCheckPermission(value = {"oa:seal:list"}, mode = SaMode.OR)
    public R<List<SealVO>> listAvailableSeals() {
        return R.ok(oaSealService.listAvailable().stream().map(SealVO::from).toList());
    }

    @GetMapping("/seal/expiring")
    @SaCheckPermission("oa:seal:list")
    public R<PageResult<SealVO>> listExpiringSeals(@RequestParam(value = "days", required = false) Integer days,
                                                   PageQuery pageQuery) {
        return R.ok(mapPageResult(oaSealService.queryExpiringPage(days, pageQuery), SealVO::from));
    }

    @GetMapping("/seal/{id}")
    @SaCheckPermission("oa:seal:list")
    public R<SealVO> getSealInfo(@PathVariable("id") Long id) {
        try {
            return R.ok(SealVO.from(oaSealService.getSealInfo(id)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("新增印章")
    @RepeatSubmit
    @PostMapping("/seal")
    @SaCheckPermission("oa:seal:add")
    public R<Void> addSeal(@RequestBody SealRequest request) {
        try {
            return R.result(oaSealService.createSeal(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改印章")
    @PutMapping("/seal")
    @SaCheckPermission("oa:seal:edit")
    public R<Void> editSeal(@RequestBody SealRequest request) {
        try {
            return R.result(oaSealService.updateSeal(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除印章")
    @DeleteMapping("/seal/{ids}")
    @SaCheckPermission("oa:seal:remove")
    public R<Void> removeSeals(@PathVariable("ids") List<Long> ids) {
        try {
            return R.result(oaSealService.removeSeals(ids));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/seal/{id}/expiry-reminder-logs")
    @SaCheckPermission("oa:seal:list")
    public R<List<SealExpiryReminderLogVO>> listSealExpiryReminderLogs(@PathVariable("id") Long id) {
        return R.ok(oaSealService.listExpiryReminderLogs(id).stream().map(SealExpiryReminderLogVO::from).toList());
    }

    @SysLog("印章到期提醒")
    @RepeatSubmit
    @PostMapping("/seal/{id}/expiry-remind")
    @SaCheckPermission("oa:seal:remind")
    public R<Void> remindSealExpiry(@PathVariable("id") Long id, @RequestBody(required = false) OaBorrowActionDTO dto) {
        try {
            return R.result(oaSealService.remindExpiry(id, dto == null ? null : dto.getRemark()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 用印申请 ====================

    @GetMapping("/seal/application/list")
    @SaCheckPermission("oa:seal:list")
    public R<PageResult<SealApplicationVO>> listSealApplications(SealApplicationRequest query, PageQuery pageQuery) {
        OaSealApplication entity = query == null ? new OaSealApplication() : query.toEntity();
        return R.ok(mapPageResult(oaSealApplicationService.queryPage(entity, pageQuery), SealApplicationVO::from));
    }

    @GetMapping("/seal/application/overdue")
    @SaCheckPermission("oa:seal:list")
    public R<PageResult<SealApplicationVO>> listOverdueSealApplications(PageQuery pageQuery) {
        return R.ok(mapPageResult(oaSealApplicationService.queryOverduePage(pageQuery), SealApplicationVO::from));
    }

    @GetMapping("/seal/application/{id}")
    @SaCheckPermission("oa:seal:list")
    public R<SealApplicationVO> getSealApplication(@PathVariable("id") Long id) {
        try {
            return R.ok(SealApplicationVO.from(oaSealApplicationService.getApplicationInfo(id)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/seal/application/{id}/handover-logs")
    @SaCheckPermission("oa:seal:list")
    public R<List<SealHandoverLogVO>> listSealHandoverLogs(@PathVariable("id") Long id) {
        return R.ok(oaSealApplicationService.listHandoverLogs(id).stream().map(SealHandoverLogVO::from).toList());
    }

    @GetMapping("/seal/application/{id}/reminder-logs")
    @SaCheckPermission("oa:seal:list")
    public R<List<BorrowReminderLogVO>> listSealReminderLogs(@PathVariable("id") Long id) {
        return R.ok(oaSealApplicationService.listReminderLogs(id).stream().map(BorrowReminderLogVO::from).toList());
    }

    @SysLog("新增用印申请")
    @RepeatSubmit
    @PostMapping("/seal/application")
    @SaCheckPermission("oa:seal:add")
    public R<Void> addSealApplication(@RequestBody SealApplicationRequest request) {
        try {
            return R.result(oaSealApplicationService.createApplication(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改用印申请")
    @PutMapping("/seal/application")
    @SaCheckPermission("oa:seal:edit")
    public R<Void> editSealApplication(@RequestBody SealApplicationRequest request) {
        try {
            return R.result(oaSealApplicationService.updateApplication(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除用印申请")
    @DeleteMapping("/seal/application/{ids}")
    @SaCheckPermission("oa:seal:remove")
    public R<Void> removeSealApplications(@PathVariable("ids") List<Long> ids) {
        try {
            return R.result(oaSealApplicationService.removeApplications(ids));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("提交用印申请")
    @RepeatSubmit
    @PostMapping("/seal/application/submit/{id}")
    @SaCheckPermission("oa:seal:submit")
    public R<Void> submitSealApplication(@PathVariable("id") Long id) {
        try {
            return R.result(oaSealApplicationService.submitApplication(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("取消用印申请")
    @PutMapping("/seal/application/cancel/{id}")
    @SaCheckPermission("oa:seal:cancel")
    public R<Void> cancelSealApplication(@PathVariable("id") Long id) {
        try {
            return R.result(oaSealApplicationService.cancelApplication(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("确认借出印章")
    @PutMapping("/seal/application/{id}/borrow")
    @SaCheckPermission("oa:borrow:confirm")
    public R<Void> confirmSealBorrow(@PathVariable("id") Long id,
                                     @RequestBody(required = false) OaBorrowActionDTO dto) {
        try {
            return R.result(oaSealApplicationService.confirmBorrow(id,
                    dto == null ? null : dto.getRemark(),
                    dto == null ? null : dto.getAttachmentUrl()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("确认归还印章")
    @PutMapping("/seal/application/{id}/return")
    @SaCheckPermission("oa:borrow:return")
    public R<Void> confirmSealReturn(@PathVariable("id") Long id,
                                     @RequestBody(required = false) OaBorrowActionDTO dto) {
        try {
            return R.result(oaSealApplicationService.confirmReturn(id,
                    dto == null ? null : dto.getRemark(),
                    dto == null ? null : dto.getAttachmentUrl()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("催还印章")
    @RepeatSubmit
    @PostMapping("/seal/application/{id}/remind")
    @SaCheckPermission("oa:borrow:remind")
    public R<Void> remindSeal(@PathVariable("id") Long id, @RequestBody(required = false) OaBorrowActionDTO dto) {
        try {
            return R.result(oaSealApplicationService.remind(id, dto == null ? null : dto.getRemark()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 印章续期 ====================

    @GetMapping("/seal/renewal/list")
    @SaCheckPermission("oa:seal:list")
    public R<PageResult<SealRenewalVO>> listSealRenewals(SealRenewalRequest query, PageQuery pageQuery) {
        OaSealRenewal entity = query == null ? new OaSealRenewal() : query.toEntity();
        return R.ok(mapPageResult(oaSealRenewalService.queryPage(entity, pageQuery), SealRenewalVO::from));
    }

    @GetMapping("/seal/renewal/{id}")
    @SaCheckPermission("oa:seal:list")
    public R<SealRenewalVO> getSealRenewal(@PathVariable("id") Long id) {
        try {
            return R.ok(SealRenewalVO.from(oaSealRenewalService.getRenewalInfo(id)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("新增印章续期申请")
    @RepeatSubmit
    @PostMapping("/seal/renewal")
    @SaCheckPermission("oa:seal-renewal:add")
    public R<Void> addSealRenewal(@RequestBody SealRenewalRequest request) {
        try {
            return R.result(oaSealRenewalService.createRenewal(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改印章续期申请")
    @PutMapping("/seal/renewal")
    @SaCheckPermission("oa:seal-renewal:edit")
    public R<Void> editSealRenewal(@RequestBody SealRenewalRequest request) {
        try {
            return R.result(oaSealRenewalService.updateRenewal(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除印章续期申请")
    @DeleteMapping("/seal/renewal/{ids}")
    @SaCheckPermission("oa:seal-renewal:remove")
    public R<Void> removeSealRenewals(@PathVariable("ids") List<Long> ids) {
        try {
            return R.result(oaSealRenewalService.removeRenewals(ids));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("提交印章续期申请")
    @RepeatSubmit
    @PostMapping("/seal/renewal/submit/{id}")
    @SaCheckPermission("oa:seal-renewal:submit")
    public R<Void> submitSealRenewal(@PathVariable("id") Long id) {
        try {
            return R.result(oaSealRenewalService.submitRenewal(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("取消印章续期申请")
    @PutMapping("/seal/renewal/cancel/{id}")
    @SaCheckPermission("oa:seal-renewal:cancel")
    public R<Void> cancelSealRenewal(@PathVariable("id") Long id) {
        try {
            return R.result(oaSealRenewalService.cancelRenewal(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 证照台账 ====================

    @GetMapping("/license/list")
    @SaCheckPermission("oa:license:list")
    public R<PageResult<LicenseVO>> listLicenses(LicenseRequest query, PageQuery pageQuery) {
        OaLicense entity = query == null ? new OaLicense() : query.toEntity();
        return R.ok(mapPageResult(oaLicenseService.queryPage(entity, pageQuery), LicenseVO::from));
    }

    @GetMapping("/license/available")
    @SaCheckPermission(value = {"oa:license:list"}, mode = SaMode.OR)
    public R<List<LicenseVO>> listAvailableLicenses() {
        return R.ok(oaLicenseService.listAvailable().stream().map(LicenseVO::from).toList());
    }

    @GetMapping("/license/expiring")
    @SaCheckPermission("oa:license:list")
    public R<PageResult<LicenseVO>> listExpiringLicenses(@RequestParam(value = "days", required = false) Integer days,
                                                         PageQuery pageQuery) {
        return R.ok(mapPageResult(oaLicenseService.queryExpiringPage(days, pageQuery), LicenseVO::from));
    }

    @GetMapping("/license/{id}")
    @SaCheckPermission("oa:license:list")
    public R<LicenseVO> getLicenseInfo(@PathVariable("id") Long id) {
        try {
            return R.ok(LicenseVO.from(oaLicenseService.getLicenseInfo(id)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("新增证照")
    @RepeatSubmit
    @PostMapping("/license")
    @SaCheckPermission("oa:license:add")
    public R<Void> addLicense(@RequestBody LicenseRequest request) {
        try {
            return R.result(oaLicenseService.createLicense(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改证照")
    @PutMapping("/license")
    @SaCheckPermission("oa:license:edit")
    public R<Void> editLicense(@RequestBody LicenseRequest request) {
        try {
            return R.result(oaLicenseService.updateLicense(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除证照")
    @DeleteMapping("/license/{ids}")
    @SaCheckPermission("oa:license:remove")
    public R<Void> removeLicenses(@PathVariable("ids") List<Long> ids) {
        try {
            return R.result(oaLicenseService.removeLicenses(ids));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/license/{id}/expiry-reminder-logs")
    @SaCheckPermission("oa:license:list")
    public R<List<LicenseExpiryReminderLogVO>> listLicenseExpiryReminderLogs(@PathVariable("id") Long id) {
        return R.ok(oaLicenseService.listExpiryReminderLogs(id).stream().map(LicenseExpiryReminderLogVO::from).toList());
    }

    @SysLog("证照到期提醒")
    @RepeatSubmit
    @PostMapping("/license/{id}/expiry-remind")
    @SaCheckPermission("oa:license:remind")
    public R<Void> remindLicenseExpiry(@PathVariable("id") Long id,
                                       @RequestBody(required = false) OaBorrowActionDTO dto) {
        try {
            return R.result(oaLicenseService.remindExpiry(id, dto == null ? null : dto.getRemark()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 证照借用 ====================

    @GetMapping("/license/borrow/list")
    @SaCheckPermission("oa:license:list")
    public R<PageResult<LicenseBorrowVO>> listLicenseBorrows(LicenseBorrowRequest query, PageQuery pageQuery) {
        OaLicenseBorrow entity = query == null ? new OaLicenseBorrow() : query.toEntity();
        return R.ok(mapPageResult(oaLicenseBorrowService.queryPage(entity, pageQuery), LicenseBorrowVO::from));
    }

    @GetMapping("/license/borrow/overdue")
    @SaCheckPermission("oa:license:list")
    public R<PageResult<LicenseBorrowVO>> listOverdueLicenseBorrows(PageQuery pageQuery) {
        return R.ok(mapPageResult(oaLicenseBorrowService.queryOverduePage(pageQuery), LicenseBorrowVO::from));
    }

    @GetMapping("/license/borrow/{id}")
    @SaCheckPermission("oa:license:list")
    public R<LicenseBorrowVO> getLicenseBorrow(@PathVariable("id") Long id) {
        try {
            return R.ok(LicenseBorrowVO.from(oaLicenseBorrowService.getBorrowInfo(id)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/license/borrow/{id}/handover-logs")
    @SaCheckPermission("oa:license:list")
    public R<List<LicenseHandoverLogVO>> listLicenseHandoverLogs(@PathVariable("id") Long id) {
        return R.ok(oaLicenseBorrowService.listHandoverLogs(id).stream().map(LicenseHandoverLogVO::from).toList());
    }

    @GetMapping("/license/borrow/{id}/reminder-logs")
    @SaCheckPermission("oa:license:list")
    public R<List<BorrowReminderLogVO>> listLicenseReminderLogs(@PathVariable("id") Long id) {
        return R.ok(oaLicenseBorrowService.listReminderLogs(id).stream().map(BorrowReminderLogVO::from).toList());
    }

    @SysLog("新增证照借用申请")
    @RepeatSubmit
    @PostMapping("/license/borrow")
    @SaCheckPermission("oa:license:add")
    public R<Void> addLicenseBorrow(@RequestBody LicenseBorrowRequest request) {
        try {
            return R.result(oaLicenseBorrowService.createBorrow(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改证照借用申请")
    @PutMapping("/license/borrow")
    @SaCheckPermission("oa:license:edit")
    public R<Void> editLicenseBorrow(@RequestBody LicenseBorrowRequest request) {
        try {
            return R.result(oaLicenseBorrowService.updateBorrow(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除证照借用申请")
    @DeleteMapping("/license/borrow/{ids}")
    @SaCheckPermission("oa:license:remove")
    public R<Void> removeLicenseBorrows(@PathVariable("ids") List<Long> ids) {
        try {
            return R.result(oaLicenseBorrowService.removeBorrows(ids));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("提交证照借用申请")
    @RepeatSubmit
    @PostMapping("/license/borrow/submit/{id}")
    @SaCheckPermission("oa:license:submit")
    public R<Void> submitLicenseBorrow(@PathVariable("id") Long id) {
        try {
            return R.result(oaLicenseBorrowService.submitBorrow(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("取消证照借用申请")
    @PutMapping("/license/borrow/cancel/{id}")
    @SaCheckPermission("oa:license:cancel")
    public R<Void> cancelLicenseBorrow(@PathVariable("id") Long id) {
        try {
            return R.result(oaLicenseBorrowService.cancelBorrow(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("确认借出证照")
    @PutMapping("/license/borrow/{id}/borrow")
    @SaCheckPermission("oa:borrow:confirm")
    public R<Void> confirmLicenseBorrow(@PathVariable("id") Long id,
                                        @RequestBody(required = false) OaBorrowActionDTO dto) {
        try {
            return R.result(oaLicenseBorrowService.confirmBorrow(id,
                    dto == null ? null : dto.getRemark(),
                    dto == null ? null : dto.getAttachmentUrl()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("确认归还证照")
    @PutMapping("/license/borrow/{id}/return")
    @SaCheckPermission("oa:borrow:return")
    public R<Void> confirmLicenseReturn(@PathVariable("id") Long id,
                                        @RequestBody(required = false) OaBorrowActionDTO dto) {
        try {
            return R.result(oaLicenseBorrowService.confirmReturn(id,
                    dto == null ? null : dto.getRemark(),
                    dto == null ? null : dto.getAttachmentUrl()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("催还证照")
    @RepeatSubmit
    @PostMapping("/license/borrow/{id}/remind")
    @SaCheckPermission("oa:borrow:remind")
    public R<Void> remindLicense(@PathVariable("id") Long id, @RequestBody(required = false) OaBorrowActionDTO dto) {
        try {
            return R.result(oaLicenseBorrowService.remind(id, dto == null ? null : dto.getRemark()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 证照续期 ====================

    @GetMapping("/license/renewal/list")
    @SaCheckPermission("oa:license:list")
    public R<PageResult<LicenseRenewalVO>> listLicenseRenewals(LicenseRenewalRequest query, PageQuery pageQuery) {
        OaLicenseRenewal entity = query == null ? new OaLicenseRenewal() : query.toEntity();
        return R.ok(mapPageResult(oaLicenseRenewalService.queryPage(entity, pageQuery), LicenseRenewalVO::from));
    }

    @GetMapping("/license/renewal/{id}")
    @SaCheckPermission("oa:license:list")
    public R<LicenseRenewalVO> getLicenseRenewal(@PathVariable("id") Long id) {
        try {
            return R.ok(LicenseRenewalVO.from(oaLicenseRenewalService.getRenewalInfo(id)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("新增证照续期申请")
    @RepeatSubmit
    @PostMapping("/license/renewal")
    @SaCheckPermission("oa:license-renewal:add")
    public R<Void> addLicenseRenewal(@RequestBody LicenseRenewalRequest request) {
        try {
            return R.result(oaLicenseRenewalService.createRenewal(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改证照续期申请")
    @PutMapping("/license/renewal")
    @SaCheckPermission("oa:license-renewal:edit")
    public R<Void> editLicenseRenewal(@RequestBody LicenseRenewalRequest request) {
        try {
            return R.result(oaLicenseRenewalService.updateRenewal(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除证照续期申请")
    @DeleteMapping("/license/renewal/{ids}")
    @SaCheckPermission("oa:license-renewal:remove")
    public R<Void> removeLicenseRenewals(@PathVariable("ids") List<Long> ids) {
        try {
            return R.result(oaLicenseRenewalService.removeRenewals(ids));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("提交证照续期申请")
    @RepeatSubmit
    @PostMapping("/license/renewal/submit/{id}")
    @SaCheckPermission("oa:license-renewal:submit")
    public R<Void> submitLicenseRenewal(@PathVariable("id") Long id) {
        try {
            return R.result(oaLicenseRenewalService.submitRenewal(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("取消证照续期申请")
    @PutMapping("/license/renewal/cancel/{id}")
    @SaCheckPermission("oa:license-renewal:cancel")
    public R<Void> cancelLicenseRenewal(@PathVariable("id") Long id) {
        try {
            return R.result(oaLicenseRenewalService.cancelRenewal(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 借还聚合统计 ====================

    @GetMapping("/borrow-management/summary")
    @SaCheckPermission("oa:borrow:list")
    public R<OaBorrowManagementSummaryDTO> borrowManagementSummary() {
        return R.ok(oaBorrowManagementService.getSummary());
    }

    @GetMapping("/borrow-management/stats")
    @SaCheckPermission("oa:borrow:list")
    public R<OaBorrowManagementStatsDTO> borrowManagementStats() {
        return R.ok(oaBorrowManagementService.getStats());
    }

    private <S, T> PageResult<T> mapPageResult(PageResult<S> source, Function<S, T> mapper) {
        if (source == null) {
            return new PageResult<>(List.of(), 0L, 1, 10);
        }
        List<T> items = source.getItems() == null
                ? List.of()
                : source.getItems().stream().map(mapper).toList();
        return new PageResult<>(items, source.getTotal(), source.getPageNum(), source.getPageSize());
    }
}
