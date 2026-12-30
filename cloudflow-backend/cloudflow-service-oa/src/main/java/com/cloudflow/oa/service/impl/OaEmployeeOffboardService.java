package com.cloudflow.oa.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.BizExpenseClaim;
import com.cloudflow.oa.domain.BizPaymentRequest;
import com.cloudflow.oa.domain.BizPurchaseRequest;
import com.cloudflow.oa.domain.BusinessTrip;
import com.cloudflow.oa.domain.OaLicenseBorrow;
import com.cloudflow.oa.domain.OaSealApplication;
import com.cloudflow.oa.domain.VehicleUsage;
import com.cloudflow.oa.domain.vo.ExpenseClaimVO;
import com.cloudflow.oa.domain.vo.ExpenseItemVO;
import com.cloudflow.oa.mapper.BizExpenseClaimMapper;
import com.cloudflow.oa.mapper.BizPaymentRequestMapper;
import com.cloudflow.oa.mapper.BizPurchaseRequestMapper;
import com.cloudflow.oa.mapper.BusinessTripMapper;
import com.cloudflow.oa.mapper.OaEmployeeOffboardMapper;
import com.cloudflow.oa.mapper.OaLicenseBorrowMapper;
import com.cloudflow.oa.mapper.OaSealApplicationMapper;
import com.cloudflow.oa.mapper.VehicleUsageMapper;
import com.cloudflow.oa.service.IExpenseClaimService;
import com.cloudflow.oa.service.IOaBudgetService;
import com.cloudflow.oa.service.IPurchaseRequestService;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.util.OaBorrowConstants;
import com.cloudflow.oa.util.VehicleConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OaEmployeeOffboardService {

    private static final String AUTO_CANCEL_OPERATOR = "hr-employee-left";
    private static final String OFFBOARD_CANCEL_REASON = "员工离职自动撤单";
    private static final List<String> CANCELLABLE_STATUSES = List.of("DRAFT", "APPROVING", "PENDING");
    private static final List<String> APPROVING_STATUSES = List.of("APPROVING", "PENDING");

    private final BusinessTripMapper businessTripMapper;
    private final BizExpenseClaimMapper bizExpenseClaimMapper;
    private final BizPaymentRequestMapper bizPaymentRequestMapper;
    private final BizPurchaseRequestMapper bizPurchaseRequestMapper;
    private final OaSealApplicationMapper oaSealApplicationMapper;
    private final OaLicenseBorrowMapper oaLicenseBorrowMapper;
    private final VehicleUsageMapper vehicleUsageMapper;
    private final OaEmployeeOffboardMapper oaEmployeeOffboardMapper;
    private final IExpenseClaimService expenseClaimService;
    private final IPurchaseRequestService purchaseRequestService;
    private final IOaBudgetService oaBudgetService;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Audit(name = "离职自动撤销 OA 单据", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void cancelPendingDocumentsForEmployeeLeft(Long tenantId, Long userId, String sourceEventId) {
        int tripCount = cancelTrips(tenantId, userId);
        int sealCount = cancelSealApplications(tenantId, userId);
        int licenseCount = cancelLicenseBorrows(tenantId, userId);
        int vehicleCount = cancelVehicleUsages(tenantId, userId);
        int expenseCount = cancelExpenseClaims(tenantId, userId);
        int paymentCount = cancelPaymentRequests(tenantId, userId);
        int purchaseCount = cancelPurchaseRequests(tenantId, userId);

        if (expenseCount > 0 || paymentCount > 0 || purchaseCount > 0) {
            log.info("oa employee-left auto-cancel completed for additional business forms, eventId={}, tenantId={}, userId={}, expenseCount={}, paymentCount={}, purchaseCount={}",
                    sourceEventId, tenantId, userId, expenseCount, paymentCount, purchaseCount);
        }

        log.info("oa employee-left auto-cancel completed, eventId={}, tenantId={}, userId={}, tripCount={}, sealCount={}, licenseCount={}, vehicleCount={}, expenseCount={}, paymentCount={}, purchaseCount={}",
                sourceEventId, tenantId, userId, tripCount, sealCount, licenseCount, vehicleCount, expenseCount, paymentCount, purchaseCount);
    }

    private int cancelTrips(Long tenantId, Long userId) {
        List<BusinessTrip> trips = oaEmployeeOffboardMapper.selectCancellableTrips(tenantId, userId, CANCELLABLE_STATUSES);
        int count = 0;
        LocalDateTime now = LocalDateTime.now();
        for (BusinessTrip trip : trips) {
            int updated = businessTripMapper.cancelForOffboard(
                    tenantId, trip.getId(), CANCELLABLE_STATUSES, "CANCELLED", AUTO_CANCEL_OPERATOR, now);
            if (updated > 0) {
                count += updated;
                oaWorkflowBridgeService.cancelWorkflowForTenant(
                        tenantId, OaBusinessTypes.BUSINESS_TRIP, trip.getId(), trip.getInstanceId(), OFFBOARD_CANCEL_REASON);
            }
        }
        return count;
    }

    private int cancelSealApplications(Long tenantId, Long userId) {
        List<OaSealApplication> applications = oaEmployeeOffboardMapper.selectCancellableSealApplications(tenantId, userId, CANCELLABLE_STATUSES);
        int count = 0;
        LocalDateTime now = LocalDateTime.now();
        for (OaSealApplication application : applications) {
            int updated = oaSealApplicationMapper.cancelForOffboard(
                    tenantId, application.getId(), CANCELLABLE_STATUSES, OaBorrowConstants.STATUS_CANCELLED, AUTO_CANCEL_OPERATOR, now);
            if (updated > 0) {
                count += updated;
                oaWorkflowBridgeService.cancelWorkflowForTenant(
                        tenantId, OaBusinessTypes.SEAL_APPLICATION, application.getId(), application.getInstanceId(), OFFBOARD_CANCEL_REASON);
            }
        }
        return count;
    }

    private int cancelLicenseBorrows(Long tenantId, Long userId) {
        List<OaLicenseBorrow> borrows = oaEmployeeOffboardMapper.selectCancellableLicenseBorrows(tenantId, userId, CANCELLABLE_STATUSES);
        int count = 0;
        LocalDateTime now = LocalDateTime.now();
        for (OaLicenseBorrow borrow : borrows) {
            int updated = oaLicenseBorrowMapper.cancelForOffboard(
                    tenantId, borrow.getId(), CANCELLABLE_STATUSES, OaBorrowConstants.STATUS_CANCELLED, AUTO_CANCEL_OPERATOR, now);
            if (updated > 0) {
                count += updated;
                oaWorkflowBridgeService.cancelWorkflowForTenant(
                        tenantId, OaBusinessTypes.LICENSE_BORROW, borrow.getId(), borrow.getInstanceId(), OFFBOARD_CANCEL_REASON);
            }
        }
        return count;
    }

    private int cancelVehicleUsages(Long tenantId, Long userId) {
        List<String> cancellableVehicleStatuses = List.of(
                VehicleConstants.USAGE_STATUS_DRAFT, VehicleConstants.USAGE_STATUS_PENDING);
        List<VehicleUsage> usages = oaEmployeeOffboardMapper.selectCancellableVehicleUsages(
                tenantId, userId, cancellableVehicleStatuses);
        int count = 0;
        LocalDateTime now = LocalDateTime.now();
        for (VehicleUsage usage : usages) {
            int updated = vehicleUsageMapper.cancelForOffboard(
                    tenantId, usage.getUsageId(), cancellableVehicleStatuses,
                    VehicleConstants.USAGE_STATUS_CANCELLED, AUTO_CANCEL_OPERATOR, now);
            if (updated > 0) {
                count += updated;
                oaWorkflowBridgeService.cancelWorkflowForTenant(
                        tenantId, OaBusinessTypes.VEHICLE_APPROVAL, usage.getUsageId(), usage.getProcessInstanceId(), OFFBOARD_CANCEL_REASON);
            }
        }
        return count;
    }

    private int cancelExpenseClaims(Long tenantId, Long userId) {
        List<BizExpenseClaim> claims = oaEmployeeOffboardMapper.selectCancellableExpenseClaims(tenantId, userId, CANCELLABLE_STATUSES);
        int count = 0;
        LocalDateTime now = LocalDateTime.now();
        for (BizExpenseClaim claim : claims) {
            if (APPROVING_STATUSES.contains(claim.getStatus())) {
                releaseExpenseBudget(claim.getId());
            }
            int updated = bizExpenseClaimMapper.cancelForOffboard(
                    tenantId, claim.getId(), CANCELLABLE_STATUSES, "CANCELLED", AUTO_CANCEL_OPERATOR, now);
            if (updated > 0) {
                count += updated;
                oaWorkflowBridgeService.cancelWorkflowForTenant(
                        tenantId, OaBusinessTypes.EXPENSE_CLAIM, claim.getId(), claim.getInstanceId(), OFFBOARD_CANCEL_REASON);
            }
        }
        return count;
    }

    private int cancelPaymentRequests(Long tenantId, Long userId) {
        List<BizPaymentRequest> payments = oaEmployeeOffboardMapper.selectCancellablePaymentRequests(tenantId, userId, CANCELLABLE_STATUSES);
        int count = 0;
        LocalDateTime now = LocalDateTime.now();
        for (BizPaymentRequest payment : payments) {
            if (APPROVING_STATUSES.contains(payment.getStatus())) {
                releasePaymentBudget(payment);
            }
            int updated = bizPaymentRequestMapper.cancelForOffboard(
                    tenantId, payment.getId(), CANCELLABLE_STATUSES, "CANCELLED", AUTO_CANCEL_OPERATOR, now);
            if (updated > 0) {
                count += updated;
                oaWorkflowBridgeService.cancelWorkflowForTenant(
                        tenantId, OaBusinessTypes.PAYMENT_REQUEST, payment.getId(), payment.getInstanceId(), OFFBOARD_CANCEL_REASON);
            }
        }
        return count;
    }

    private int cancelPurchaseRequests(Long tenantId, Long userId) {
        List<BizPurchaseRequest> purchases = oaEmployeeOffboardMapper.selectCancellablePurchaseRequests(tenantId, userId, CANCELLABLE_STATUSES);
        int count = 0;
        LocalDateTime now = LocalDateTime.now();
        for (BizPurchaseRequest purchase : purchases) {
            if (APPROVING_STATUSES.contains(purchase.getStatus())) {
                purchaseRequestService.releaseBudgetOnRejected(purchase.getId());
            }
            int updated = bizPurchaseRequestMapper.cancelForOffboard(
                    tenantId, purchase.getId(), CANCELLABLE_STATUSES, "CANCELLED", "DRAFT", AUTO_CANCEL_OPERATOR, now);
            if (updated > 0) {
                count += updated;
                oaWorkflowBridgeService.cancelWorkflowForTenant(
                        tenantId, OaBusinessTypes.PURCHASE_REQUEST, purchase.getId(), purchase.getInstanceId(), OFFBOARD_CANCEL_REASON);
            }
        }
        return count;
    }

    private void releaseExpenseBudget(Long claimId) {
        ExpenseClaimVO claim = expenseClaimService.getClaimWithItems(claimId);
        if (claim == null) {
            return;
        }
        List<ExpenseItemVO> items = claim.getItems();
        if (items == null || items.isEmpty()) {
            oaBudgetService.releaseBudget(
                    OaBusinessTypes.EXPENSE_CLAIM,
                    claim.getId(),
                    claim.getClaimNo(),
                    claim.getDeptId(),
                    claim.getDeptName(),
                    claim.getProjectId(),
                    claim.getProjectName(),
                    claim.getBudgetSubjectCode(),
                    claim.getBudgetSubjectName(),
                    claim.getTotalAmount(),
                    "申请人离职自动撤回释放预算"
            );
            return;
        }
        for (ExpenseItemVO item : items) {
            oaBudgetService.releaseBudget(
                    OaBusinessTypes.EXPENSE_CLAIM,
                    claim.getId(),
                    claim.getClaimNo(),
                    claim.getDeptId(),
                    claim.getDeptName(),
                    claim.getProjectId(),
                    claim.getProjectName(),
                    item.getBudgetSubjectCode() != null && !item.getBudgetSubjectCode().isBlank() ? item.getBudgetSubjectCode() : claim.getBudgetSubjectCode(),
                    item.getBudgetSubjectName() != null && !item.getBudgetSubjectName().isBlank() ? item.getBudgetSubjectName() : claim.getBudgetSubjectName(),
                    item.getAmount(),
                    "申请人离职自动撤回释放预算"
            );
        }
    }

    private void releasePaymentBudget(BizPaymentRequest payment) {
        if (payment == null) {
            return;
        }
        oaBudgetService.releaseBudget(
                OaBusinessTypes.PAYMENT_REQUEST,
                payment.getId(),
                payment.getPaymentNo(),
                payment.getDeptId(),
                payment.getDeptName(),
                payment.getProjectId(),
                payment.getProjectName(),
                payment.getBudgetSubjectCode(),
                payment.getBudgetSubjectName(),
                payment.getAmount(),
                "申请人离职自动撤回释放预算"
        );
    }
}
