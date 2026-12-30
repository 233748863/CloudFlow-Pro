package com.cloudflow.oa.service.impl;

import com.cloudflow.common.core.security.UserDeletionGuard;
import com.cloudflow.oa.mapper.BizExpenseClaimMapper;
import com.cloudflow.oa.mapper.BizPaymentRequestMapper;
import com.cloudflow.oa.mapper.BizPurchaseRequestMapper;
import com.cloudflow.oa.mapper.BusinessTripMapper;
import com.cloudflow.oa.mapper.OaLicenseBorrowMapper;
import com.cloudflow.oa.mapper.OaSealApplicationMapper;
import com.cloudflow.oa.mapper.VehicleUsageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class OaUserDeletionGuard implements UserDeletionGuard {

    private final BizExpenseClaimMapper bizExpenseClaimMapper;
    private final BizPaymentRequestMapper bizPaymentRequestMapper;
    private final BizPurchaseRequestMapper bizPurchaseRequestMapper;
    private final BusinessTripMapper businessTripMapper;
    private final OaLicenseBorrowMapper oaLicenseBorrowMapper;
    private final OaSealApplicationMapper oaSealApplicationMapper;
    private final VehicleUsageMapper vehicleUsageMapper;

    @Override
    public List<String> findBlockingReferences(Long userId) {
        List<String> result = new ArrayList<>();
        List<String> draftPending = List.of("DRAFT", "PENDING");
        List<String> activeCustody = List.of("DRAFT", "PENDING", "APPROVED", "BORROWED", "OVERDUE");
        addIfPresent(result, "OA报销单", bizExpenseClaimMapper.countBlockingByUserId(userId, draftPending));
        addIfPresent(result, "OA付款申请", bizPaymentRequestMapper.countBlockingByUserId(userId, draftPending));
        addIfPresent(result, "OA采购申请", bizPurchaseRequestMapper.countBlockingByUserId(userId, draftPending));
        addIfPresent(result, "OA出差申请", businessTripMapper.countBlockingByUserId(userId, draftPending));
        addIfPresent(result, "OA用印申请", oaSealApplicationMapper.countBlockingByUserId(userId, activeCustody));
        addIfPresent(result, "OA证照借用", oaLicenseBorrowMapper.countBlockingByUserId(userId, activeCustody));
        addIfPresent(result, "OA派车申请", vehicleUsageMapper.countBlockingByApplicantId(userId, List.of("0", "1", "3")));
        return result;
    }

    private void addIfPresent(List<String> result, String label, Long count) {
        if (count != null && count > 0) {
            result.add(label + " " + count + " 条");
        }
    }
}
