package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.excel.utils.ExcelUtil;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.BizExpenseClaim;
import com.cloudflow.oa.domain.BizPaymentRequest;
import com.cloudflow.oa.domain.BusinessTrip;
import com.cloudflow.oa.domain.OaExpenseStandard;
import com.cloudflow.oa.domain.dto.BusinessTripRequest;
import com.cloudflow.oa.domain.dto.ExpenseClaimRequest;
import com.cloudflow.oa.domain.dto.ExpenseStandardRequest;
import com.cloudflow.oa.domain.dto.PaymentConfirmPaidRequest;
import com.cloudflow.oa.domain.dto.PaymentRequestDTO;
import com.cloudflow.oa.domain.dto.VehicleExpenseConvertDTO;
import com.cloudflow.oa.domain.export.BusinessTripExportVo;
import com.cloudflow.oa.domain.export.ExpenseClaimExportVo;
import com.cloudflow.oa.domain.export.PaymentRequestExportVo;
import com.cloudflow.oa.domain.vo.BusinessTripVO;
import com.cloudflow.oa.domain.vo.ExpenseClaimVO;
import com.cloudflow.oa.domain.vo.ExpenseStandardVO;
import com.cloudflow.oa.domain.vo.MonthlyAmountStatVO;
import com.cloudflow.oa.domain.vo.PaymentRequestVO;
import com.cloudflow.oa.service.IBusinessTripService;
import com.cloudflow.oa.service.IExpenseClaimService;
import com.cloudflow.oa.service.IOaExpenseStandardService;
import com.cloudflow.oa.service.IPaymentRequestService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/**
 * 费用与出差统一 Controller（整合出差、报销、费用标准与付款申请）
 */
@RestController
@RequiredArgsConstructor
public class ExpensePaymentController {

    private final IBusinessTripService businessTripService;
    private final IExpenseClaimService expenseClaimService;
    private final IOaExpenseStandardService oaExpenseStandardService;
    private final IPaymentRequestService paymentRequestService;

    // ==================== 出差申请 (/business-trip) ====================

    @GetMapping("/business-trip/list")
    @SaCheckPermission("oa:trip:list")
    public R<Page<BusinessTripVO>> listBusinessTrips(
            BusinessTripRequest query,
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize) {
        BusinessTrip filter = query == null ? new BusinessTrip() : query.toEntity();
        IPage<BusinessTrip> page = businessTripService.queryPage(filter, pageNum, pageSize);
        return R.ok(toVoPage(page, BusinessTripVO::from));
    }

    @SysLog("导出出差申请")
    @GetMapping("/business-trip/export")
    @SaCheckPermission("oa:trip:list")
    public void exportBusinessTrips(BusinessTripRequest query, HttpServletResponse response) {
        BusinessTrip filter = query == null ? new BusinessTrip() : query.toEntity();
        List<BusinessTripExportVo> rows = businessTripService.queryPage(filter, 1, Integer.MAX_VALUE)
                .getRecords()
                .stream()
                .map(BusinessTripExportVo::from)
                .toList();
        ExcelUtil.exportExcel(rows, "出差申请", BusinessTripExportVo.class, response);
    }

    @GetMapping("/business-trip/{id}")
    @SaCheckPermission("oa:trip:list")
    public R<BusinessTripVO> getBusinessTripInfo(@PathVariable("id") Long id) {
        BusinessTrip trip = businessTripService.getAccessibleTrip(id);
        return trip != null ? R.ok(BusinessTripVO.from(trip)) : R.fail("出差申请不存在");
    }

    @SysLog("新增出差申请")
    @RepeatSubmit
    @PostMapping("/business-trip")
    @SaCheckPermission("oa:trip:add")
    public R<Void> addBusinessTrip(@RequestBody BusinessTripRequest request) {
        return R.result(businessTripService.createTrip(request.toEntity()));
    }

    @SysLog("修改出差申请")
    @PutMapping("/business-trip")
    @SaCheckPermission("oa:trip:edit")
    public R<Void> editBusinessTrip(@RequestBody BusinessTripRequest request) {
        if (request == null || request.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.result(businessTripService.updateTrip(request.toEntity()));
    }

    @SysLog("删除出差申请")
    @DeleteMapping("/business-trip/{ids}")
    @SaCheckPermission("oa:trip:remove")
    public R<Void> removeBusinessTrips(@PathVariable("ids") List<Long> ids) {
        return R.result(businessTripService.deleteTrips(ids));
    }

    @SysLog("提交出差申请")
    @RepeatSubmit
    @PostMapping("/business-trip/submit/{id}")
    @SaCheckPermission("oa:trip:submit")
    public R<Void> submitBusinessTrip(@PathVariable("id") Long id) {
        return R.result(businessTripService.submitTrip(id));
    }

    @SysLog("取消出差申请")
    @PutMapping("/business-trip/cancel/{id}")
    @SaCheckPermission("oa:trip:cancel")
    public R<Void> cancelBusinessTrip(@PathVariable("id") Long id) {
        return R.result(businessTripService.cancelTrip(id));
    }

    // ==================== 报销申请 (/expense/claim) ====================

    @GetMapping("/expense/claim/list")
    @SaCheckPermission("oa:expense:list")
    public R<Page<ExpenseClaimVO>> listExpenseClaims(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long userId) {
        Page<BizExpenseClaim> page = expenseClaimService.queryPage(pageNum, pageSize, status, category, userId);
        return R.ok(toVoPage(page, ExpenseClaimVO::from));
    }

    @SysLog("导出报销申请")
    @GetMapping("/expense/claim/export")
    @SaCheckPermission("oa:expense:list")
    public void exportExpenseClaims(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long userId,
            HttpServletResponse response) {
        List<ExpenseClaimExportVo> rows = expenseClaimService.listForExport(status, category, userId)
                .stream()
                .map(ExpenseClaimExportVo::from)
                .toList();
        ExcelUtil.exportExcel(rows, "报销申请", ExpenseClaimExportVo.class, response);
    }

    @GetMapping("/expense/claim/{id}")
    @SaCheckPermission("oa:expense:list")
    public R<ExpenseClaimVO> getExpenseClaimInfo(@PathVariable Long id) {
        return R.ok(expenseClaimService.getClaimWithItems(id));
    }

    @SysLog("新增报销申请")
    @RepeatSubmit
    @PostMapping("/expense/claim")
    @SaCheckPermission("oa:expense:add")
    public R<Long> addExpenseClaim(@RequestBody ExpenseClaimRequest request) {
        try {
            BizExpenseClaim claim = request.toEntity();
            return expenseClaimService.createClaim(claim, request.toItemEntities()) ? R.ok(claim.getId()) : R.fail("创建失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改报销申请")
    @PutMapping("/expense/claim")
    @SaCheckPermission("oa:expense:edit")
    public R<Void> editExpenseClaim(@RequestBody ExpenseClaimRequest request) {
        try {
            return expenseClaimService.updateClaim(request.toEntity(), request.toItemEntities()) ? R.ok() : R.fail("更新失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除报销申请")
    @DeleteMapping("/expense/claim/{ids}")
    @SaCheckPermission("oa:expense:remove")
    public R<Void> removeExpenseClaims(@PathVariable Long[] ids) {
        return expenseClaimService.deleteClaims(ids) ? R.ok() : R.fail("删除失败");
    }

    @SysLog("提交报销申请")
    @RepeatSubmit
    @PostMapping("/expense/claim/submit/{id}")
    @SaCheckPermission("oa:expense:submit")
    public R<Void> submitExpenseClaim(@PathVariable Long id) {
        try {
            return expenseClaimService.submitClaim(id) ? R.ok() : R.fail("提交失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("确认报销打款")
    @RepeatSubmit
    @PostMapping("/expense/claim/{id}/pay")
    @SaCheckPermission("oa:expense:pay")
    public R<Void> confirmExpenseClaimPaid(@PathVariable Long id) {
        try {
            return expenseClaimService.confirmPaid(id) ? R.ok() : R.fail("确认打款失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("车辆费用转报销单")
    @RepeatSubmit
    @PostMapping("/expense/claim/convert")
    @SaCheckPermission("oa:expense:add")
    public R<Void> convertVehicleExpense(@RequestBody VehicleExpenseConvertDTO dto) {
        return expenseClaimService.convertVehicleExpenseToClaim(dto.getVehicleExpenseIds(), dto.getUserId())
                ? R.ok() : R.fail("转换失败");
    }

    @GetMapping("/expense/claim/stats/dept")
    @SaCheckPermission("oa:expense:list")
    public R<List<MonthlyAmountStatVO>> getMonthlyExpenseByDept(@RequestParam String month) {
        return R.ok(expenseClaimService.getMonthlyExpenseByDept(month));
    }

    @GetMapping("/expense/claim/stats/category")
    @SaCheckPermission("oa:expense:list")
    public R<List<MonthlyAmountStatVO>> getMonthlyExpenseByCategory(@RequestParam String month) {
        return R.ok(expenseClaimService.getMonthlyExpenseByCategory(month));
    }

    // ==================== 费用标准 (/expense/standard) ====================

    @GetMapping({"/expense/standard/page", "/expense/standard/list"})
    @SaCheckPermission("oa:expense:list")
    public R<Page<ExpenseStandardVO>> pageExpenseStandards(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String positionLevel,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<OaExpenseStandard> page = oaExpenseStandardService.page(
                keyword, positionLevel, category, city, status, pageNum, pageSize);
        return R.ok(toVoPage(page, ExpenseStandardVO::from));
    }

    @GetMapping("/expense/standard/active")
    @SaCheckPermission("oa:expense:list")
    public R<List<ExpenseStandardVO>> listActiveExpenseStandards() {
        return R.ok(oaExpenseStandardService.listActive().stream().map(ExpenseStandardVO::from).toList());
    }

    @GetMapping("/expense/standard/{id}")
    @SaCheckPermission("oa:expense:list")
    public R<ExpenseStandardVO> getExpenseStandardInfo(@PathVariable("id") Long standardId) {
        return R.ok(ExpenseStandardVO.from(oaExpenseStandardService.getById(standardId)));
    }

    @SysLog("新增费用标准")
    @RepeatSubmit
    @PostMapping("/expense/standard")
    @SaCheckPermission("oa:expense:add")
    public R<Void> addExpenseStandard(@RequestBody ExpenseStandardRequest request) {
        try {
            return oaExpenseStandardService.save(request.toEntity()) ? R.ok() : R.fail("新增失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改费用标准")
    @PutMapping("/expense/standard")
    @SaCheckPermission("oa:expense:edit")
    public R<Void> editExpenseStandard(@RequestBody ExpenseStandardRequest request) {
        try {
            return oaExpenseStandardService.update(request.toEntity()) ? R.ok() : R.fail("更新失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除费用标准")
    @DeleteMapping("/expense/standard/{id}")
    @SaCheckPermission("oa:expense:remove")
    public R<Void> removeExpenseStandard(@PathVariable("id") Long standardId) {
        return oaExpenseStandardService.remove(standardId) ? R.ok() : R.fail("删除失败");
    }

    // ==================== 付款申请 (/payment/request) ====================

    @GetMapping("/payment/request/list")
    @SaCheckPermission("oa:payment:list")
    public R<Page<PaymentRequestVO>> listPaymentRequests(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String paymentType,
            @RequestParam(required = false) Long userId) {
        Page<BizPaymentRequest> page = paymentRequestService.queryPage(pageNum, pageSize, status, paymentType, userId);
        return R.ok(toVoPage(page, PaymentRequestVO::from));
    }

    @SysLog("导出付款申请")
    @GetMapping("/payment/request/export")
    @SaCheckPermission("oa:payment:list")
    public void exportPaymentRequests(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String paymentType,
            @RequestParam(required = false) Long userId,
            HttpServletResponse response) {
        List<PaymentRequestExportVo> rows = paymentRequestService.listForExport(status, paymentType, userId)
                .stream()
                .map(PaymentRequestExportVo::from)
                .toList();
        ExcelUtil.exportExcel(rows, "付款申请", PaymentRequestExportVo.class, response);
    }

    @GetMapping("/payment/request/{id}")
    @SaCheckPermission("oa:payment:list")
    public R<PaymentRequestVO> getPaymentRequestInfo(@PathVariable Long id) {
        return R.ok(PaymentRequestVO.from(paymentRequestService.getAccessiblePayment(id)));
    }

    @SysLog("新增付款申请")
    @RepeatSubmit
    @PostMapping("/payment/request")
    @SaCheckPermission("oa:payment:add")
    public R<Void> addPaymentRequest(@RequestBody PaymentRequestDTO request) {
        BizPaymentRequest payment = request.toEntity();
        payment.setUserId(UserContext.getUserId());
        payment.setUserName(UserContext.getUserName());
        payment.setDeptId(UserContext.getDeptId());
        payment.setDeptName(UserContext.getDeptName());
        LocalDateTime now = LocalDateTime.now();
        payment.setCreateBy(UserContext.getUserName());
        payment.setCreateTime(now);
        payment.setUpdateTime(now);
        payment.setPaymentNo(paymentRequestService.generatePaymentNo());
        payment.setStatus("DRAFT");
        try {
            return paymentRequestService.createPayment(payment) ? R.ok() : R.fail("创建失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改付款申请")
    @PutMapping("/payment/request")
    @SaCheckPermission("oa:payment:edit")
    public R<Void> editPaymentRequest(@RequestBody PaymentRequestDTO request) {
        try {
            return paymentRequestService.updatePayment(request.toEntity()) ? R.ok() : R.fail("更新失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除付款申请")
    @DeleteMapping("/payment/request/{ids}")
    @SaCheckPermission("oa:payment:remove")
    public R<Void> removePaymentRequests(@PathVariable Long[] ids) {
        if (ids == null || ids.length == 0) {
            return R.fail("请选择要删除的付款申请");
        }
        try {
            return paymentRequestService.removePayments(Arrays.asList(ids)) ? R.ok() : R.fail("删除失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("提交付款申请")
    @RepeatSubmit
    @PostMapping("/payment/request/submit/{id}")
    @SaCheckPermission("oa:payment:submit")
    public R<Void> submitPaymentRequest(@PathVariable Long id) {
        try {
            return paymentRequestService.submitPayment(id) ? R.ok() : R.fail("提交失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("确认付款")
    @RepeatSubmit
    @PostMapping("/payment/request/{id}/pay")
    @SaCheckPermission("oa:payment:pay")
    public R<Void> confirmPaymentRequestPaid(@PathVariable Long id,
                                             @RequestBody(required = false) PaymentConfirmPaidRequest request) {
        try {
            return paymentRequestService.confirmPaid(id, request) ? R.ok() : R.fail("确认付款失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/payment/request/stats/dept")
    @SaCheckPermission("oa:payment:list")
    public R<List<MonthlyAmountStatVO>> getMonthlyPaymentByDept(@RequestParam String month) {
        return R.ok(paymentRequestService.getMonthlyPaymentByDept(month));
    }

    private <E, V> Page<V> toVoPage(IPage<E> source, Function<E, V> converter) {
        Page<V> target = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<E> records = source.getRecords();
        target.setRecords(records == null ? List.of() : records.stream().map(converter).toList());
        return target;
    }
}
