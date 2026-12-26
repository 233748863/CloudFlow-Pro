package com.cloudflow.oa.mapper;

import com.cloudflow.oa.domain.BizPaymentRequest;
import java.math.BigDecimal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OaSettlementPaymentMapper {
    BizPaymentRequest payment(@Param("tenantId") Long tenantId, @Param("settlementId") String settlementId);

    record Source(Long settlementId, Long employeeId, Long userId, String userName, String employeeName,
            Long deptId, String deptName, String settlementNo, BigDecimal amount, String status, String approvalStatus,
            String instanceId, Long paymentRequestId, Long submitterUserId, Integer workflowRevision,
            String workflowDecision, String financeNodeId, Long decisionActor, Long settlementEmployeeUserId,
            boolean callbackEffectExists) { }
}
