package com.cloudflow.oa.mapper;

import com.cloudflow.oa.domain.BizPaymentRequest;
import java.math.BigDecimal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OaHrPaymentMapper {
    BizPaymentRequest sourcePayment(@Param("tenantId") Long tenantId, @Param("advanceId") String advanceId);
    BizPaymentRequest lockPayment(@Param("tenantId") Long tenantId, @Param("paymentId") Long paymentId);

    record AdvanceSource(Long advanceId, Long employeeId, Long userId, String userName, String employeeName,
            Long deptId, String deptName, String advanceNo, BigDecimal amount, String purpose,
            String status, String approvalStatus, String instanceId, Long paymentRequestId) { }
}
