package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.benefit.HrBenefitRequestDTO;
import com.cloudflow.hr.domain.dto.benefit.HrBenefitRequestQueryDTO;
import com.cloudflow.hr.domain.dto.benefit.HrMallItemDTO;
import com.cloudflow.hr.domain.dto.benefit.HrMallItemQueryDTO;
import com.cloudflow.hr.domain.dto.benefit.HrMallOrderPlaceDTO;
import com.cloudflow.hr.domain.dto.benefit.HrMallOrderQueryDTO;
import com.cloudflow.hr.domain.dto.benefit.HrPointTransactionQueryDTO;
import com.cloudflow.hr.domain.vo.benefit.HrBenefitMineVO;
import com.cloudflow.hr.domain.vo.benefit.HrBenefitRequestVO;
import com.cloudflow.hr.domain.vo.benefit.HrMallItemVO;
import com.cloudflow.hr.domain.vo.benefit.HrMallOrderVO;
import com.cloudflow.hr.domain.vo.benefit.HrPointAccountVO;
import com.cloudflow.hr.domain.vo.benefit.HrPointTransactionVO;
import com.cloudflow.hr.service.IHrBenefitMineService;
import com.cloudflow.hr.service.IHrBenefitRequestService;
import com.cloudflow.hr.service.IHrMallItemService;
import com.cloudflow.hr.service.IHrMallOrderService;
import com.cloudflow.hr.service.IHrPointAccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * HR 福利申领、积分账户与积分商城控制器。
 */
@RestController
@RequestMapping("/benefit")
@RequiredArgsConstructor
public class HrBenefitMallController {

    private final IHrBenefitMineService hrBenefitMineService;
    private final IHrBenefitRequestService hrBenefitRequestService;
    private final IHrPointAccountService hrPointAccountService;
    private final IHrMallItemService hrMallItemService;
    private final IHrMallOrderService hrMallOrderService;

    // ==================== 我的福利总览 ====================

    @GetMapping("/mine")
    @SaCheckPermission("hr:benefit:mine")
    public R<HrBenefitMineVO> mineSummary() {
        return R.ok(hrBenefitMineService.loadMineSummary());
    }

    // ==================== 福利申领 ====================

    @GetMapping("/requests")
    @SaCheckPermission("hr:benefit:request:list")
    public R<PageResult<HrBenefitRequestVO>> pageRequests(@Validated @ModelAttribute HrBenefitRequestQueryDTO query) {
        return R.ok(hrBenefitRequestService.page(query));
    }

    @GetMapping("/requests/{id}")
    @SaCheckPermission("hr:benefit:request:list")
    public R<HrBenefitRequestVO> getRequest(@PathVariable Long id) {
        return R.ok(hrBenefitRequestService.get(id));
    }

    @GetMapping("/requests/mine")
    @SaCheckPermission("hr:benefit:mine")
    public R<PageResult<HrBenefitRequestVO>> myRequests(@Validated @ModelAttribute HrBenefitRequestQueryDTO query) {
        return R.ok(hrBenefitRequestService.listMine(query));
    }

    @SysLog("新增福利申领")
    @RepeatSubmit
    @PostMapping("/requests")
    @SaCheckPermission("hr:benefit:request:add")
    public R<Long> createRequest(@Validated @RequestBody HrBenefitRequestDTO dto) {
        return R.ok(hrBenefitRequestService.createRequest(dto));
    }

    @SysLog("修改福利申领")
    @PutMapping("/requests/{id}")
    @SaCheckPermission("hr:benefit:request:edit")
    public R<Void> updateRequest(@PathVariable Long id, @Validated @RequestBody HrBenefitRequestDTO dto) {
        hrBenefitRequestService.updateRequest(id, dto);
        return R.ok();
    }

    @SysLog("提交福利申领审批")
    @RepeatSubmit
    @PostMapping("/requests/{id}/submit")
    @SaCheckPermission("hr:benefit:request:submit")
    public R<String> submitRequest(@PathVariable Long id) {
        return R.ok(hrBenefitRequestService.submitWorkflow(id));
    }

    @SysLog("撤销福利申领")
    @RepeatSubmit
    @PostMapping("/requests/{id}/cancel")
    @SaCheckPermission("hr:benefit:request:cancel")
    public R<Void> cancelRequest(@PathVariable Long id, @RequestParam(required = false) String reason) {
        hrBenefitRequestService.cancelRequest(id, reason);
        return R.ok();
    }

    // ==================== 积分账户 ====================

    @GetMapping("/points/mine")
    @SaCheckPermission("hr:benefit:point:view")
    public R<HrPointAccountVO> myPointAccount() {
        return R.ok(hrPointAccountService.getMyAccount());
    }

    @GetMapping("/points/employees/{employeeId}")
    @SaCheckPermission("hr:benefit:point:view")
    public R<HrPointAccountVO> getPointAccountByEmployee(@PathVariable Long employeeId) {
        return R.ok(hrPointAccountService.getEmployeeAccount(employeeId));
    }

    @GetMapping("/points/{accountId}/transactions")
    @SaCheckPermission("hr:benefit:point:txn")
    public R<PageResult<HrPointTransactionVO>> pointTransactions(@PathVariable Long accountId,
                                                                 @Validated @ModelAttribute HrPointTransactionQueryDTO query) {
        return R.ok(hrPointAccountService.listTransactions(accountId, query));
    }

    @SysLog("积分手动调整")
    @RepeatSubmit
    @PostMapping("/points/manual-adjust")
    @SaCheckPermission("hr:benefit:point:adjust")
    public R<Long> manualAdjustPoints(@RequestParam Long employeeId,
                                      @RequestParam Integer points,
                                      @RequestParam String direction,
                                      @RequestParam(required = false) String remark) {
        return R.ok(hrPointAccountService.manualAdjust(employeeId, points, direction, remark));
    }

    // ==================== 积分商城商品 ====================

    @GetMapping("/mall/items")
    @SaCheckPermission("hr:benefit:mall:browse")
    public R<PageResult<HrMallItemVO>> pageMallItems(@Validated @ModelAttribute HrMallItemQueryDTO query) {
        return R.ok(hrMallItemService.page(query));
    }

    @GetMapping("/mall/items/{id}")
    @SaCheckPermission("hr:benefit:mall:browse")
    public R<HrMallItemVO> getMallItem(@PathVariable Long id) {
        return R.ok(hrMallItemService.get(id));
    }

    @SysLog("新增积分商品")
    @RepeatSubmit
    @PostMapping("/mall/items")
    @SaCheckPermission("hr:benefit:mall:edit")
    public R<Long> createMallItem(@Validated @RequestBody HrMallItemDTO dto) {
        return R.ok(hrMallItemService.createItem(dto));
    }

    @SysLog("修改积分商品")
    @PutMapping("/mall/items/{id}")
    @SaCheckPermission("hr:benefit:mall:edit")
    public R<Void> updateMallItem(@PathVariable Long id, @Validated @RequestBody HrMallItemDTO dto) {
        hrMallItemService.updateItem(id, dto);
        return R.ok();
    }

    @SysLog("商品上架")
    @RepeatSubmit
    @PostMapping("/mall/items/{id}/on-shelf")
    @SaCheckPermission("hr:benefit:mall:on-shelf")
    public R<Void> onShelfMallItem(@PathVariable Long id) {
        hrMallItemService.onShelf(id);
        return R.ok();
    }

    @SysLog("商品下架")
    @RepeatSubmit
    @PostMapping("/mall/items/{id}/off-shelf")
    @SaCheckPermission("hr:benefit:mall:off-shelf")
    public R<Void> offShelfMallItem(@PathVariable Long id) {
        hrMallItemService.offShelf(id);
        return R.ok();
    }

    // ==================== 积分商城订单 ====================

    @GetMapping("/mall/orders")
    @SaCheckPermission("hr:benefit:order:list")
    public R<PageResult<HrMallOrderVO>> pageMallOrders(@Validated @ModelAttribute HrMallOrderQueryDTO query) {
        return R.ok(hrMallOrderService.page(query));
    }

    @GetMapping("/mall/orders/mine")
    @SaCheckPermission("hr:benefit:order:my")
    public R<PageResult<HrMallOrderVO>> myMallOrders(@Validated @ModelAttribute HrMallOrderQueryDTO query) {
        return R.ok(hrMallOrderService.listMine(query));
    }

    @GetMapping("/mall/orders/{id}")
    @SaCheckPermission("hr:benefit:order:list")
    public R<HrMallOrderVO> getMallOrder(@PathVariable Long id) {
        return R.ok(hrMallOrderService.get(id));
    }

    @SysLog("积分商城下单")
    @RepeatSubmit
    @PostMapping("/mall/orders")
    @SaCheckPermission("hr:benefit:order:place")
    public R<Long> placeMallOrder(@Validated @RequestBody HrMallOrderPlaceDTO dto) {
        return R.ok(hrMallOrderService.placeOrder(dto));
    }

    @SysLog("订单发货")
    @RepeatSubmit
    @PostMapping("/mall/orders/{id}/ship")
    @SaCheckPermission("hr:benefit:order:ship")
    public R<Void> shipMallOrder(@PathVariable Long id,
                                 @RequestParam String expressCompany,
                                 @RequestParam String expressNo) {
        hrMallOrderService.ship(id, expressCompany, expressNo);
        return R.ok();
    }

    @SysLog("订单取消")
    @RepeatSubmit
    @PostMapping("/mall/orders/{id}/cancel")
    @SaCheckPermission("hr:benefit:order:cancel")
    public R<Void> cancelMallOrder(@PathVariable Long id, @RequestParam(required = false) String reason) {
        hrMallOrderService.cancel(id, reason);
        return R.ok();
    }

    @SysLog("确认收货")
    @RepeatSubmit
    @PostMapping("/mall/orders/{id}/complete")
    @SaCheckPermission("hr:benefit:order:my")
    public R<Void> completeMallOrder(@PathVariable Long id) {
        hrMallOrderService.complete(id);
        return R.ok();
    }
}
