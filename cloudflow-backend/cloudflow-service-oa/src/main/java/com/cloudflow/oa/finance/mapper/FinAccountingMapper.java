package com.cloudflow.oa.finance.mapper;

import com.cloudflow.oa.finance.domain.FinAccount;
import com.cloudflow.oa.finance.domain.FinApLedger;
import com.cloudflow.oa.finance.domain.FinBankStatement;
import com.cloudflow.oa.finance.domain.FinVoucher;
import com.cloudflow.oa.finance.domain.FinVoucherLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface FinAccountingMapper {

    // ==================== 会计科目表 ====================
    List<FinAccount> selectAccounts(@Param("tenantId") Long tenantId, @Param("accountType") String accountType);

    FinAccount selectAccountByCode(@Param("tenantId") Long tenantId, @Param("accountCode") String accountCode);

    int insertAccount(FinAccount account);

    int updateAccount(FinAccount account);

    // ==================== 记账凭证与分录 ====================
    List<FinVoucher> selectVouchers(
            @Param("tenantId") Long tenantId,
            @Param("periodMonth") String periodMonth,
            @Param("status") String status,
            @Param("sourceType") String sourceType,
            @Param("limit") int limit);

    FinVoucher selectVoucherById(@Param("tenantId") Long tenantId, @Param("voucherId") Long voucherId);

    FinVoucher selectVoucherBySource(
            @Param("tenantId") Long tenantId,
            @Param("sourceType") String sourceType,
            @Param("sourceId") Long sourceId);

    long countVouchersByPeriod(@Param("tenantId") Long tenantId, @Param("periodMonth") String periodMonth);

    int insertVoucher(FinVoucher voucher);

    int insertVoucherLine(FinVoucherLine line);

    List<FinVoucherLine> selectLinesByVoucherId(@Param("tenantId") Long tenantId, @Param("voucherId") Long voucherId);

    List<FinVoucherLine> selectLinesByVoucherIds(@Param("tenantId") Long tenantId, @Param("voucherIds") List<Long> voucherIds);

    int markVoucherPosted(
            @Param("tenantId") Long tenantId,
            @Param("voucherId") Long voucherId,
            @Param("postedBy") String postedBy,
            @Param("postedTime") LocalDateTime postedTime);

    int markVoucherReversed(
            @Param("tenantId") Long tenantId,
            @Param("voucherId") Long voucherId,
            @Param("reversedVoucherId") Long reversedVoucherId,
            @Param("updateBy") String updateBy,
            @Param("updateTime") LocalDateTime updateTime);

    List<TrialBalanceRow> selectPostedTrialBalance(
            @Param("tenantId") Long tenantId,
            @Param("periodMonth") String periodMonth);

    // ==================== 统一应付台账 ====================
    List<FinApLedger> selectApLedgers(
            @Param("tenantId") Long tenantId,
            @Param("status") String status,
            @Param("supplierName") String supplierName,
            @Param("limit") int limit);

    FinApLedger selectApById(@Param("tenantId") Long tenantId, @Param("apId") Long apId);

    FinApLedger selectApBySource(
            @Param("tenantId") Long tenantId,
            @Param("sourceType") String sourceType,
            @Param("sourceId") Long sourceId);

    int insertApLedger(FinApLedger ap);

    int updateApPayment(
            @Param("tenantId") Long tenantId,
            @Param("apId") Long apId,
            @Param("paidAmount") BigDecimal paidAmount,
            @Param("unpaidAmount") BigDecimal unpaidAmount,
            @Param("status") String status,
            @Param("updateBy") String updateBy,
            @Param("updateTime") LocalDateTime updateTime);

    // ==================== 银行流水与认领对账 ====================
    List<FinBankStatement> selectBankStatements(
            @Param("tenantId") Long tenantId,
            @Param("matchStatus") String matchStatus,
            @Param("direction") String direction,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("limit") int limit);

    FinBankStatement selectBankStatementById(@Param("tenantId") Long tenantId, @Param("statementId") Long statementId);

    long countBankStatementBySerial(
            @Param("tenantId") Long tenantId,
            @Param("bankAccountNo") String bankAccountNo,
            @Param("serialNo") String serialNo);

    int insertBankStatement(FinBankStatement statement);

    int markBankStatementMatched(
            @Param("tenantId") Long tenantId,
            @Param("statementId") Long statementId,
            @Param("matchStatus") String matchStatus,
            @Param("matchedBizType") String matchedBizType,
            @Param("matchedBizId") Long matchedBizId,
            @Param("matchedBizNo") String matchedBizNo,
            @Param("matchedVoucherId") Long matchedVoucherId,
            @Param("matchedBy") String matchedBy,
            @Param("matchedTime") LocalDateTime matchedTime);

    List<PaymentMatchCandidate> selectPaidPaymentsForMatch(@Param("tenantId") Long tenantId);

    record TrialBalanceRow(
            String accountCode,
            String accountName,
            String accountType,
            String balanceDirection,
            BigDecimal periodDebit,
            BigDecimal periodCredit) {
    }

    record PaymentMatchCandidate(
            Long paymentId,
            String paymentNo,
            String payeeName,
            BigDecimal amount,
            String bankSerialNo) {
    }
}
