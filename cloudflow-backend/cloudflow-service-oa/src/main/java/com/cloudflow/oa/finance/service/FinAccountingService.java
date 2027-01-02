package com.cloudflow.oa.finance.service;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.oa.domain.BizExpenseClaim;
import com.cloudflow.oa.domain.BizPaymentRequest;
import com.cloudflow.oa.finance.domain.FinAccount;
import com.cloudflow.oa.finance.domain.FinApLedger;
import com.cloudflow.oa.finance.domain.FinBankStatement;
import com.cloudflow.oa.finance.domain.FinVoucher;
import com.cloudflow.oa.finance.domain.FinVoucherLine;
import com.cloudflow.oa.finance.mapper.FinAccountingMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 业财一体核心核算引擎：
 * 1. 企业标准会计科目表（COA）
 * 2. 借贷必相等自动/手工记账凭证、过账与红字冲销、科目试算平衡表
 * 3. 统一应付账款台账（AP Ledger）与账龄分析
 * 4. 银行流水导入去重、自动勾稽与人工认领对账
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FinAccountingService {

    private static final DateTimeFormatter PERIOD_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final DateTimeFormatter COMPACT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Set<String> VALID_ACCOUNT_TYPES = Set.of("ASSET", "LIABILITY", "EQUITY", "REVENUE", "EXPENSE");
    private static final Set<String> VALID_DIRECTIONS = Set.of("DEBIT", "CREDIT");

    private final FinAccountingMapper mapper;

    public record FinAccountVO(
            Long accountId, String accountCode, String accountName, String accountType,
            String balanceDirection, String parentCode, Integer levelNo, String auxiliaryType,
            boolean isLeaf, String status) implements Serializable { }

    public record FinAccountSaveRequest(
            String accountCode, String accountName, String accountType, String balanceDirection,
            String parentCode, Integer levelNo, String auxiliaryType, Boolean isLeaf, String status) implements Serializable { }

    public record VoucherLineInput(
            String accountCode, String summary, BigDecimal debitAmount, BigDecimal creditAmount,
            String auxType, Long auxId, String auxName) implements Serializable { }

    public record VoucherCreateRequest(
            LocalDate voucherDate, String voucherWord, String summary,
            String sourceType, Long sourceId, String sourceNo,
            Boolean autoPost, List<VoucherLineInput> lines) implements Serializable { }

    public record FinVoucherLineVO(
            Long lineId, Integer lineNo, String accountCode, String accountName, String summary,
            BigDecimal debitAmount, BigDecimal creditAmount, String auxType, Long auxId, String auxName) implements Serializable { }

    public record FinVoucherVO(
            Long voucherId, String voucherNo, String periodMonth, LocalDate voucherDate, String voucherWord,
            String summary, String sourceType, Long sourceId, String sourceNo,
            BigDecimal totalDebit, BigDecimal totalCredit, String status,
            String postedBy, LocalDateTime postedTime, Long reversedVoucherId,
            List<FinVoucherLineVO> lines) implements Serializable { }

    public record TrialBalanceItemVO(
            String accountCode, String accountName, String accountType, String balanceDirection,
            BigDecimal periodDebit, BigDecimal periodCredit, BigDecimal endingBalance) implements Serializable { }

    public record TrialBalanceVO(
            String periodMonth, BigDecimal totalDebit, BigDecimal totalCredit,
            boolean balanced, List<TrialBalanceItemVO> items) implements Serializable { }

    public record FinApVO(
            Long apId, String apNo, Long supplierId, String supplierName, String sourceType,
            Long sourceId, String sourceNo, Long invoiceId, LocalDate billDate, LocalDate dueDate,
            BigDecimal totalAmount, BigDecimal paidAmount, BigDecimal unpaidAmount,
            String currency, String status, long overdueDays, String remark) implements Serializable { }

    public record ApCreateRequest(
            Long supplierId, String supplierName, String sourceType, Long sourceId, String sourceNo,
            Long invoiceId, LocalDate billDate, LocalDate dueDate, BigDecimal totalAmount,
            String currency, String remark) implements Serializable { }

    public record ApSettleRequest(BigDecimal payAmount, String remark) implements Serializable { }

    public record ApAgingSummaryVO(
            BigDecimal totalUnpaid, BigDecimal notDue, BigDecimal days1To30,
            BigDecimal days31To60, BigDecimal days61To90, BigDecimal over90Days,
            int openCount) implements Serializable { }

    public record FinBankStatementVO(
            Long statementId, String bankAccountNo, String bankName, LocalDate txDate, String serialNo,
            String direction, BigDecimal amount, String counterpartyName, String counterpartyAccount,
            String purpose, String matchStatus, String matchedBizType, Long matchedBizId,
            String matchedBizNo, Long matchedVoucherId, String matchedBy, LocalDateTime matchedTime) implements Serializable { }

    public record BankStatementRowInput(
            String bankAccountNo, String bankName, LocalDate txDate, String serialNo,
            String direction, BigDecimal amount, String counterpartyName,
            String counterpartyAccount, String purpose) implements Serializable { }

    public record BankImportResultVO(int importedCount, int skippedDuplicates) implements Serializable { }

    public record BankAutoMatchResultVO(int matchedCount, int remainingUnmatched) implements Serializable { }

    public record BankClaimRequest(
            String bizType, Long bizId, String bizNo, Boolean generateVoucher, String accountCode) implements Serializable { }

    public record AutoVoucherCommand(
            Long tenantId, String sourceType, Long sourceId, String sourceNo,
            LocalDate bizDate, String counterpartyName, Long counterpartyId,
            BigDecimal grossAmount, BigDecimal taxAmount, String summary) implements Serializable { }

    // ==================== 1. 会计科目表 ====================

    @Transactional(rollbackFor = Exception.class)
    public int ensureDefaultAccounts(Long tenantId) {
        Long tid = resolveTenantId(tenantId);
        List<FinAccount> existing = mapper.selectAccounts(tid, null);
        if (existing != null && !existing.isEmpty()) {
            return 0;
        }
        String actor = currentActor();
        LocalDateTime now = LocalDateTime.now();
        List<Object[]> seeds = List.of(
                new Object[]{"1001", "库存现金", "ASSET", "DEBIT", null, 1, "NONE", 1},
                new Object[]{"1002", "银行存款", "ASSET", "DEBIT", null, 1, "NONE", 1},
                new Object[]{"1122", "应收账款", "ASSET", "DEBIT", null, 1, "CUSTOMER", 1},
                new Object[]{"2202", "应付账款", "LIABILITY", "CREDIT", null, 1, "SUPPLIER", 1},
                new Object[]{"2211", "应付职工薪酬", "LIABILITY", "CREDIT", null, 1, "EMPLOYEE", 1},
                new Object[]{"222101", "应交税费-应交增值税(进项税额)", "LIABILITY", "DEBIT", "2221", 2, "NONE", 1},
                new Object[]{"222102", "应交税费-代扣代缴个人所得税", "LIABILITY", "CREDIT", "2221", 2, "NONE", 1},
                new Object[]{"6001", "主营业务收入", "REVENUE", "CREDIT", null, 1, "CUSTOMER", 1},
                new Object[]{"6601", "销售费用", "EXPENSE", "DEBIT", null, 1, "DEPT", 1},
                new Object[]{"6602", "管理费用", "EXPENSE", "DEBIT", null, 1, "DEPT", 0},
                new Object[]{"660201", "管理费用-差旅费", "EXPENSE", "DEBIT", "6602", 2, "DEPT", 1},
                new Object[]{"660202", "管理费用-办公费", "EXPENSE", "DEBIT", "6602", 2, "DEPT", 1},
                new Object[]{"660203", "管理费用-业务招待费", "EXPENSE", "DEBIT", "6602", 2, "DEPT", 1},
                new Object[]{"660204", "管理费用-职工薪酬", "EXPENSE", "DEBIT", "6602", 2, "DEPT", 1}
        );
        int inserted = 0;
        for (Object[] row : seeds) {
            FinAccount acc = new FinAccount();
            acc.setTenantId(tid);
            acc.setAccountCode((String) row[0]);
            acc.setAccountName((String) row[1]);
            acc.setAccountType((String) row[2]);
            acc.setBalanceDirection((String) row[3]);
            acc.setParentCode((String) row[4]);
            acc.setLevelNo((Integer) row[5]);
            acc.setAuxiliaryType((String) row[6]);
            acc.setIsLeaf((Integer) row[7]);
            acc.setStatus("ACTIVE");
            acc.setCreateBy(actor);
            acc.setUpdateBy(actor);
            acc.setCreateTime(now);
            acc.setUpdateTime(now);
            mapper.insertAccount(acc);
            inserted++;
        }
        return inserted;
    }

    public List<FinAccountVO> listAccounts(String accountType) {
        Long tid = resolveTenantId(null);
        ensureDefaultAccounts(tid);
        List<FinAccount> rows = mapper.selectAccounts(tid, accountType);
        return rows == null ? List.of() : rows.stream().map(FinAccountingService::toAccountVO).toList();
    }

    @Audit(name = "维护会计科目", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public FinAccountVO saveAccount(FinAccountSaveRequest req) {
        if (req == null || !StringUtils.hasText(req.accountCode()) || !StringUtils.hasText(req.accountName())) {
            throw new ServiceException("科目编码与名称不能为空", 400);
        }
        String code = req.accountCode().trim();
        if (!code.matches("[0-9A-Za-z._-]{2,32}")) {
            throw new ServiceException("科目编码仅支持 2-32 位数字字母", 400);
        }
        String type = req.accountType() == null ? "EXPENSE" : req.accountType().trim().toUpperCase(Locale.ROOT);
        if (!VALID_ACCOUNT_TYPES.contains(type)) {
            throw new ServiceException("科目大类非法: " + type, 400);
        }
        String dir = req.balanceDirection() == null
                ? (Set.of("ASSET", "EXPENSE").contains(type) ? "DEBIT" : "CREDIT")
                : req.balanceDirection().trim().toUpperCase(Locale.ROOT);
        if (!VALID_DIRECTIONS.contains(dir)) {
            throw new ServiceException("余额方向仅支持 DEBIT 或 CREDIT", 400);
        }
        Long tid = resolveTenantId(null);
        String actor = currentActor();
        LocalDateTime now = LocalDateTime.now();
        FinAccount existing = mapper.selectAccountByCode(tid, code);
        if (existing == null) {
            FinAccount entity = new FinAccount();
            entity.setTenantId(tid);
            entity.setAccountCode(code);
            entity.setAccountName(req.accountName().trim());
            entity.setAccountType(type);
            entity.setBalanceDirection(dir);
            entity.setParentCode(StringUtils.hasText(req.parentCode()) ? req.parentCode().trim() : null);
            entity.setLevelNo(req.levelNo() == null ? (StringUtils.hasText(req.parentCode()) ? 2 : 1) : req.levelNo());
            entity.setAuxiliaryType(StringUtils.hasText(req.auxiliaryType()) ? req.auxiliaryType().trim().toUpperCase(Locale.ROOT) : "NONE");
            entity.setIsLeaf(Boolean.FALSE.equals(req.isLeaf()) ? 0 : 1);
            entity.setStatus(StringUtils.hasText(req.status()) ? req.status().trim().toUpperCase(Locale.ROOT) : "ACTIVE");
            entity.setCreateBy(actor);
            entity.setUpdateBy(actor);
            entity.setCreateTime(now);
            entity.setUpdateTime(now);
            mapper.insertAccount(entity);
            return toAccountVO(entity);
        }
        existing.setAccountName(req.accountName().trim());
        existing.setAccountType(type);
        existing.setBalanceDirection(dir);
        existing.setParentCode(StringUtils.hasText(req.parentCode()) ? req.parentCode().trim() : null);
        existing.setLevelNo(req.levelNo() == null ? existing.getLevelNo() : req.levelNo());
        existing.setAuxiliaryType(StringUtils.hasText(req.auxiliaryType()) ? req.auxiliaryType().trim().toUpperCase(Locale.ROOT) : existing.getAuxiliaryType());
        existing.setIsLeaf(req.isLeaf() == null ? existing.getIsLeaf() : (req.isLeaf() ? 1 : 0));
        existing.setStatus(StringUtils.hasText(req.status()) ? req.status().trim().toUpperCase(Locale.ROOT) : existing.getStatus());
        existing.setUpdateBy(actor);
        existing.setUpdateTime(now);
        mapper.updateAccount(existing);
        return toAccountVO(existing);
    }

    // ==================== 2. 记账凭证与自动生凭引擎 ====================

    public List<FinVoucherVO> listVouchers(String periodMonth, String status, String sourceType) {
        Long tid = resolveTenantId(null);
        List<FinVoucher> vouchers = mapper.selectVouchers(tid, periodMonth, status, sourceType, 100);
        if (vouchers == null || vouchers.isEmpty()) {
            return List.of();
        }
        List<Long> ids = vouchers.stream().map(FinVoucher::getVoucherId).toList();
        List<FinVoucherLine> allLines = mapper.selectLinesByVoucherIds(tid, ids);
        Map<Long, List<FinVoucherLineVO>> grouped = new LinkedHashMap<>();
        if (allLines != null) {
            for (FinVoucherLine l : allLines) {
                grouped.computeIfAbsent(l.getVoucherId(), k -> new ArrayList<>()).add(toLineVO(l));
            }
        }
        return vouchers.stream()
                .map(v -> toVoucherVO(v, grouped.getOrDefault(v.getVoucherId(), List.of())))
                .toList();
    }

    @Audit(name = "新增记账凭证", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public FinVoucherVO createVoucher(VoucherCreateRequest req) {
        return createVoucherForTenant(resolveTenantId(null), req);
    }

    @Transactional(rollbackFor = Exception.class)
    public FinVoucherVO createVoucherForTenant(Long tenantId, VoucherCreateRequest req) {
        Long tid = resolveTenantId(tenantId);
        ensureDefaultAccounts(tid);
        if (req == null || req.lines() == null || req.lines().size() < 2) {
            throw new ServiceException("记账凭证至少包含两条借贷分录", 400);
        }
        validateDoubleEntryLines(req.lines());

        LocalDate date = req.voucherDate() == null ? LocalDate.now() : req.voucherDate();
        String period = PERIOD_FMT.format(date);
        String word = StringUtils.hasText(req.voucherWord()) ? req.voucherWord().trim() : "记";
        String summary = StringUtils.hasText(req.summary()) ? req.summary().trim() : "业务记账凭证";
        String sourceType = StringUtils.hasText(req.sourceType()) ? req.sourceType().trim().toUpperCase(Locale.ROOT) : "MANUAL";

        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;
        List<FinVoucherLine> lineEntities = new ArrayList<>();
        int lineNo = 1;
        for (VoucherLineInput input : req.lines()) {
            FinAccount acc = mapper.selectAccountByCode(tid, input.accountCode().trim());
            if (acc == null || !"ACTIVE".equalsIgnoreCase(acc.getStatus())) {
                throw new ServiceException("会计科目不存在或已停用: " + input.accountCode(), 400);
            }
            BigDecimal dr = scale2(input.debitAmount());
            BigDecimal cr = scale2(input.creditAmount());
            totalDebit = totalDebit.add(dr);
            totalCredit = totalCredit.add(cr);

            FinVoucherLine line = new FinVoucherLine();
            line.setTenantId(tid);
            line.setLineNo(lineNo++);
            line.setAccountCode(acc.getAccountCode());
            line.setAccountName(acc.getAccountName());
            line.setSummary(StringUtils.hasText(input.summary()) ? input.summary().trim() : summary);
            line.setDebitAmount(dr);
            line.setCreditAmount(cr);
            line.setAuxType(input.auxType());
            line.setAuxId(input.auxId());
            line.setAuxName(input.auxName());
            lineEntities.add(line);
        }

        long seq = mapper.countVouchersByPeriod(tid, period) + 1L;
        String voucherNo = "PZ-" + period.replace("-", "") + "-" + String.format("%04d", seq);
        String actor = currentActor();
        LocalDateTime now = LocalDateTime.now();
        boolean postNow = Boolean.TRUE.equals(req.autoPost());

        FinVoucher voucher = new FinVoucher();
        voucher.setTenantId(tid);
        voucher.setVoucherNo(voucherNo);
        voucher.setPeriodMonth(period);
        voucher.setVoucherDate(date);
        voucher.setVoucherWord(word);
        voucher.setSummary(summary);
        voucher.setSourceType(sourceType);
        voucher.setSourceId(req.sourceId());
        voucher.setSourceNo(req.sourceNo());
        voucher.setTotalDebit(totalDebit);
        voucher.setTotalCredit(totalCredit);
        voucher.setStatus(postNow ? "POSTED" : "DRAFT");
        voucher.setPostedBy(postNow ? actor : null);
        voucher.setPostedTime(postNow ? now : null);
        voucher.setCreateBy(actor);
        voucher.setUpdateBy(actor);
        voucher.setCreateTime(now);
        voucher.setUpdateTime(now);
        mapper.insertVoucher(voucher);

        for (FinVoucherLine line : lineEntities) {
            line.setVoucherId(voucher.getVoucherId());
            mapper.insertVoucherLine(line);
        }
        return toVoucherVO(voucher, lineEntities.stream().map(FinAccountingService::toLineVO).toList());
    }

    public static void validateDoubleEntryLines(List<VoucherLineInput> lines) {
        if (lines == null || lines.size() < 2) {
            throw new ServiceException("记账凭证至少包含两条借贷分录", 400);
        }
        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;
        for (VoucherLineInput line : lines) {
            if (line == null || !StringUtils.hasText(line.accountCode())) {
                throw new ServiceException("分录会计科目编码不能为空", 400);
            }
            BigDecimal dr = scale2(line.debitAmount());
            BigDecimal cr = scale2(line.creditAmount());
            boolean hasDr = dr.compareTo(BigDecimal.ZERO) != 0;
            boolean hasCr = cr.compareTo(BigDecimal.ZERO) != 0;
            if (hasDr == hasCr) {
                throw new ServiceException("单条分录必须且仅能填写借方或贷方金额之一", 400);
            }
            totalDebit = totalDebit.add(dr);
            totalCredit = totalCredit.add(cr);
        }
        if (totalDebit.compareTo(totalCredit) != 0) {
            throw new ServiceException("借贷不平衡：借方合计 " + totalDebit.toPlainString()
                    + " != 贷方合计 " + totalCredit.toPlainString(), 400);
        }
        if (totalDebit.compareTo(BigDecimal.ZERO) == 0) {
            throw new ServiceException("凭证发生额不能为零", 400);
        }
    }

    @Audit(name = "记账凭证过账", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void postVoucher(Long voucherId) {
        Long tid = resolveTenantId(null);
        FinVoucher v = mapper.selectVoucherById(tid, voucherId);
        if (v == null) {
            throw new ServiceException("凭证不存在", 404);
        }
        if (!"DRAFT".equalsIgnoreCase(v.getStatus())) {
            throw new ServiceException("仅草稿状态凭证允许过账", 400);
        }
        int updated = mapper.markVoucherPosted(tid, voucherId, currentActor(), LocalDateTime.now());
        if (updated != 1) {
            throw new ServiceException("凭证状态已变更，过账失败", 409);
        }
    }

    @Audit(name = "已过账凭证红字冲销", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public FinVoucherVO reverseVoucher(Long voucherId, String reason) {
        Long tid = resolveTenantId(null);
        FinVoucher origin = mapper.selectVoucherById(tid, voucherId);
        if (origin == null) {
            throw new ServiceException("原凭证不存在", 404);
        }
        if (!"POSTED".equalsIgnoreCase(origin.getStatus())) {
            throw new ServiceException("仅已过账凭证允许执行红字冲销", 400);
        }
        List<FinVoucherLine> originLines = mapper.selectLinesByVoucherId(tid, voucherId);
        List<VoucherLineInput> redLines = new ArrayList<>();
        for (FinVoucherLine l : originLines) {
            redLines.add(new VoucherLineInput(
                    l.getAccountCode(),
                    "红字冲销-" + origin.getVoucherNo() + (StringUtils.hasText(reason) ? "(" + reason.trim() + ")" : ""),
                    scale2(l.getDebitAmount()).negate(),
                    scale2(l.getCreditAmount()).negate(),
                    l.getAuxType(), l.getAuxId(), l.getAuxName()));
        }
        FinVoucherVO reversal = createVoucherForTenant(tid, new VoucherCreateRequest(
                LocalDate.now(), "转", "冲销凭证 " + origin.getVoucherNo(),
                origin.getSourceType(), origin.getSourceId(), origin.getSourceNo(),
                true, redLines));
        mapper.markVoucherReversed(tid, voucherId, reversal.voucherId(), currentActor(), LocalDateTime.now());
        return reversal;
    }

    @Transactional(rollbackFor = Exception.class)
    public FinVoucherVO generateForExpenseClaim(BizExpenseClaim claim) {
        if (claim == null || claim.getId() == null || claim.getTotalAmount() == null
                || claim.getTotalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        Long tid = resolveTenantId(claim.getTenantId());
        FinVoucher existing = mapper.selectVoucherBySource(tid, "OA_EXPENSE", claim.getId());
        if (existing != null) {
            return toVoucherVO(existing, mapper.selectLinesByVoucherId(tid, existing.getVoucherId())
                    .stream().map(FinAccountingService::toLineVO).toList());
        }
        String expenseAccount = switch (claim.getCategory() == null ? "" : claim.getCategory().toUpperCase(Locale.ROOT)) {
            case "TRAVEL" -> "660201";
            case "OFFICE" -> "660202";
            case "ENTERTAIN" -> "660203";
            default -> "660202";
        };
        BigDecimal amt = scale2(claim.getTotalAmount());
        String summary = "报销打款自动生凭-" + (claim.getClaimNo() == null ? claim.getId() : claim.getClaimNo());
        return createVoucherForTenant(tid, new VoucherCreateRequest(
                LocalDate.now(), "付", summary, "OA_EXPENSE", claim.getId(), claim.getClaimNo(), true,
                List.of(
                        new VoucherLineInput(expenseAccount, summary, amt, BigDecimal.ZERO, "DEPT", claim.getDeptId(), claim.getDeptName()),
                        new VoucherLineInput("1002", summary, BigDecimal.ZERO, amt, "NONE", null, null)
                )));
    }

    @Transactional(rollbackFor = Exception.class)
    public FinVoucherVO generateForPaymentRequest(BizPaymentRequest payment) {
        if (payment == null || payment.getId() == null || payment.getAmount() == null
                || payment.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        Long tid = resolveTenantId(payment.getTenantId());
        FinVoucher existing = mapper.selectVoucherBySource(tid, "OA_PAYMENT", payment.getId());
        if (existing != null) {
            return toVoucherVO(existing, mapper.selectLinesByVoucherId(tid, existing.getVoucherId())
                    .stream().map(FinAccountingService::toLineVO).toList());
        }
        BigDecimal amt = scale2(payment.getAmount());
        String payee = StringUtils.hasText(payment.getPayeeName()) ? payment.getPayeeName() : "供应商";
        String summary = "采购/业务付款打款-" + (payment.getPaymentNo() == null ? payment.getId() : payment.getPaymentNo()) + "-" + payee;
        FinVoucherVO voucher = createVoucherForTenant(tid, new VoucherCreateRequest(
                LocalDate.now(), "付", summary, "OA_PAYMENT", payment.getId(), payment.getPaymentNo(), true,
                List.of(
                        new VoucherLineInput("2202", summary, amt, BigDecimal.ZERO, "SUPPLIER", null, payee),
                        new VoucherLineInput("1002", summary, BigDecimal.ZERO, amt, "NONE", null, null)
                )));
        // 同步结清或登记应付台账
        FinApLedger existingAp = mapper.selectApBySource(tid, "PAYMENT", payment.getId());
        if (existingAp == null) {
            LocalDate today = LocalDate.now();
            FinApLedger ap = new FinApLedger();
            ap.setTenantId(tid);
            ap.setApNo("AP-" + COMPACT_DATE.format(today) + "-" + payment.getId());
            ap.setSupplierName(payee);
            ap.setSourceType("PAYMENT");
            ap.setSourceId(payment.getId());
            ap.setSourceNo(payment.getPaymentNo());
            ap.setBillDate(today);
            ap.setDueDate(today);
            ap.setTotalAmount(amt);
            ap.setPaidAmount(amt);
            ap.setUnpaidAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            ap.setCurrency("CNY");
            ap.setStatus("PAID");
            ap.setRemark("付款单确认打款自动结清");
            ap.setCreateBy(currentActor());
            ap.setUpdateBy(currentActor());
            ap.setCreateTime(LocalDateTime.now());
            ap.setUpdateTime(LocalDateTime.now());
            mapper.insertApLedger(ap);
        } else if (!"PAID".equalsIgnoreCase(existingAp.getStatus())) {
            mapper.updateApPayment(tid, existingAp.getApId(), existingAp.getTotalAmount(),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), "PAID", currentActor(), LocalDateTime.now());
        }
        return voucher;
    }

    @Transactional(rollbackFor = Exception.class)
    public FinVoucherVO generateFromCrossModule(AutoVoucherCommand cmd) {
        if (cmd == null || !StringUtils.hasText(cmd.sourceType()) || cmd.sourceId() == null
                || cmd.grossAmount() == null || cmd.grossAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("跨模块自动生凭参数不完整", 400);
        }
        Long tid = resolveTenantId(cmd.tenantId());
        String srcType = cmd.sourceType().trim().toUpperCase(Locale.ROOT);
        FinVoucher existing = mapper.selectVoucherBySource(tid, srcType, cmd.sourceId());
        if (existing != null) {
            return toVoucherVO(existing, mapper.selectLinesByVoucherId(tid, existing.getVoucherId())
                    .stream().map(FinAccountingService::toLineVO).toList());
        }
        LocalDate date = cmd.bizDate() == null ? LocalDate.now() : cmd.bizDate();
        BigDecimal gross = scale2(cmd.grossAmount());
        BigDecimal tax = scale2(cmd.taxAmount());
        if ("CRM_RECEIVABLE".equals(srcType)) {
            String sum = StringUtils.hasText(cmd.summary()) ? cmd.summary() : "销售回款确认-" + cmd.sourceNo();
            return createVoucherForTenant(tid, new VoucherCreateRequest(
                    date, "收", sum, srcType, cmd.sourceId(), cmd.sourceNo(), true,
                    List.of(
                            new VoucherLineInput("1002", sum, gross, BigDecimal.ZERO, "NONE", null, null),
                            new VoucherLineInput("1122", sum, BigDecimal.ZERO, gross, "CUSTOMER", cmd.counterpartyId(), cmd.counterpartyName())
                    )));
        }
        if ("HR_PAYROLL".equals(srcType)) {
            if (tax.compareTo(BigDecimal.ZERO) < 0 || tax.compareTo(gross) > 0) {
                throw new ServiceException("发薪凭证个税金额非法", 400);
            }
            BigDecimal bankPay = gross.subtract(tax);
            String sum = StringUtils.hasText(cmd.summary()) ? cmd.summary() : "月度发薪批次自动生凭-" + cmd.sourceNo();
            List<VoucherLineInput> lines = new ArrayList<>();
            lines.add(new VoucherLineInput("2211", sum, gross, BigDecimal.ZERO, "EMPLOYEE", null, cmd.sourceNo()));
            if (tax.compareTo(BigDecimal.ZERO) > 0) {
                lines.add(new VoucherLineInput("222102", sum + "-代扣个税", BigDecimal.ZERO, tax, "NONE", null, null));
            }
            if (bankPay.compareTo(BigDecimal.ZERO) > 0) {
                lines.add(new VoucherLineInput("1002", sum + "-银行实发", BigDecimal.ZERO, bankPay, "NONE", null, null));
            }
            return createVoucherForTenant(tid, new VoucherCreateRequest(
                    date, "付", sum, srcType, cmd.sourceId(), cmd.sourceNo(), true, lines));
        }
        throw new ServiceException("不支持的自动生凭来源类型: " + srcType, 400);
    }

    public TrialBalanceVO getTrialBalance(String periodMonth) {
        Long tid = resolveTenantId(null);
        ensureDefaultAccounts(tid);
        String targetPeriod = StringUtils.hasText(periodMonth) ? periodMonth.trim() : PERIOD_FMT.format(LocalDate.now());
        List<FinAccountingMapper.TrialBalanceRow> rows = mapper.selectPostedTrialBalance(tid, targetPeriod);
        BigDecimal totalDr = BigDecimal.ZERO;
        BigDecimal totalCr = BigDecimal.ZERO;
        List<TrialBalanceItemVO> items = new ArrayList<>();
        if (rows != null) {
            for (FinAccountingMapper.TrialBalanceRow r : rows) {
                BigDecimal dr = scale2(r.periodDebit());
                BigDecimal cr = scale2(r.periodCredit());
                totalDr = totalDr.add(dr);
                totalCr = totalCr.add(cr);
                BigDecimal ending = "DEBIT".equalsIgnoreCase(r.balanceDirection()) ? dr.subtract(cr) : cr.subtract(dr);
                items.add(new TrialBalanceItemVO(
                        r.accountCode(), r.accountName(), r.accountType(), r.balanceDirection(), dr, cr, ending));
            }
        }
        return new TrialBalanceVO(targetPeriod, totalDr, totalCr, totalDr.compareTo(totalCr) == 0, items);
    }

    // ==================== 3. 统一应付台账与账龄 ====================

    public List<FinApVO> listApLedgers(String status, String supplierName) {
        Long tid = resolveTenantId(null);
        List<FinApLedger> rows = mapper.selectApLedgers(tid, status, supplierName, 200);
        LocalDate today = LocalDate.now();
        return rows == null ? List.of() : rows.stream().map(ap -> toApVO(ap, today)).toList();
    }

    @Audit(name = "登记应付账款台账", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public FinApVO createApBill(ApCreateRequest req) {
        if (req == null || !StringUtils.hasText(req.supplierName()) || req.totalAmount() == null
                || req.totalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("供应商名称与正数应付金额不能为空", 400);
        }
        Long tid = resolveTenantId(null);
        LocalDate billDate = req.billDate() == null ? LocalDate.now() : req.billDate();
        LocalDate dueDate = req.dueDate() == null ? billDate.plusDays(30) : req.dueDate();
        BigDecimal total = scale2(req.totalAmount());
        String actor = currentActor();
        LocalDateTime now = LocalDateTime.now();

        FinApLedger ap = new FinApLedger();
        ap.setTenantId(tid);
        ap.setApNo("AP-" + COMPACT_DATE.format(billDate) + "-" + (System.currentTimeMillis() % 100000L));
        ap.setSupplierId(req.supplierId());
        ap.setSupplierName(req.supplierName().trim());
        ap.setSourceType(StringUtils.hasText(req.sourceType()) ? req.sourceType().trim().toUpperCase(Locale.ROOT) : "MANUAL");
        ap.setSourceId(req.sourceId());
        ap.setSourceNo(req.sourceNo());
        ap.setInvoiceId(req.invoiceId());
        ap.setBillDate(billDate);
        ap.setDueDate(dueDate);
        ap.setTotalAmount(total);
        ap.setPaidAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        ap.setUnpaidAmount(total);
        ap.setCurrency(StringUtils.hasText(req.currency()) ? req.currency().trim().toUpperCase(Locale.ROOT) : "CNY");
        ap.setStatus("OPEN");
        ap.setRemark(req.remark());
        ap.setCreateBy(actor);
        ap.setUpdateBy(actor);
        ap.setCreateTime(now);
        ap.setUpdateTime(now);
        mapper.insertApLedger(ap);
        return toApVO(ap, LocalDate.now());
    }

    @Audit(name = "核销应付账款", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public FinApVO settleApBill(Long apId, ApSettleRequest req) {
        if (req == null || req.payAmount() == null || req.payAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("核销付款金额必须大于零", 400);
        }
        Long tid = resolveTenantId(null);
        FinApLedger ap = mapper.selectApById(tid, apId);
        if (ap == null) {
            throw new ServiceException("应付台账不存在", 404);
        }
        BigDecimal unpaid = scale2(ap.getUnpaidAmount());
        BigDecimal pay = scale2(req.payAmount());
        if (pay.compareTo(unpaid) > 0) {
            throw new ServiceException("本次付款核销金额不能超过未付余额: " + unpaid.toPlainString(), 400);
        }
        BigDecimal newPaid = scale2(ap.getPaidAmount()).add(pay);
        BigDecimal newUnpaid = unpaid.subtract(pay);
        String newStatus = newUnpaid.compareTo(BigDecimal.ZERO) == 0 ? "PAID" : "PARTIAL";
        mapper.updateApPayment(tid, apId, newPaid, newUnpaid, newStatus, currentActor(), LocalDateTime.now());
        ap.setPaidAmount(newPaid);
        ap.setUnpaidAmount(newUnpaid);
        ap.setStatus(newStatus);
        return toApVO(ap, LocalDate.now());
    }

    public ApAgingSummaryVO getApAgingSummary() {
        Long tid = resolveTenantId(null);
        List<FinApLedger> rows = mapper.selectApLedgers(tid, null, null, 1000);
        return computeApAging(rows == null ? List.of() : rows, LocalDate.now());
    }

    public static ApAgingSummaryVO computeApAging(List<FinApLedger> rows, LocalDate today) {
        BigDecimal totalUnpaid = BigDecimal.ZERO;
        BigDecimal notDue = BigDecimal.ZERO;
        BigDecimal d1To30 = BigDecimal.ZERO;
        BigDecimal d31To60 = BigDecimal.ZERO;
        BigDecimal d61To90 = BigDecimal.ZERO;
        BigDecimal over90 = BigDecimal.ZERO;
        int openCount = 0;
        for (FinApLedger ap : rows) {
            if (ap == null || "PAID".equalsIgnoreCase(ap.getStatus()) || "VOID".equalsIgnoreCase(ap.getStatus())) {
                continue;
            }
            BigDecimal unpaid = scale2(ap.getUnpaidAmount());
            if (unpaid.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            openCount++;
            totalUnpaid = totalUnpaid.add(unpaid);
            long overdue = ap.getDueDate() == null ? 0L : ChronoUnit.DAYS.between(ap.getDueDate(), today);
            if (overdue <= 0L) {
                notDue = notDue.add(unpaid);
            } else if (overdue <= 30L) {
                d1To30 = d1To30.add(unpaid);
            } else if (overdue <= 60L) {
                d31To60 = d31To60.add(unpaid);
            } else if (overdue <= 90L) {
                d61To90 = d61To90.add(unpaid);
            } else {
                over90 = over90.add(unpaid);
            }
        }
        return new ApAgingSummaryVO(totalUnpaid, notDue, d1To30, d31To60, d61To90, over90, openCount);
    }

    // ==================== 4. 银行流水导入与智能认领对账 ====================

    public List<FinBankStatementVO> listBankStatements(String matchStatus, String direction, LocalDate startDate, LocalDate endDate) {
        Long tid = resolveTenantId(null);
        List<FinBankStatement> rows = mapper.selectBankStatements(tid, matchStatus, direction, startDate, endDate, 200);
        return rows == null ? List.of() : rows.stream().map(FinAccountingService::toBankVO).toList();
    }

    @Audit(name = "批量导入银行对账流水", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public BankImportResultVO importBankStatements(List<BankStatementRowInput> rows) {
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException("导入银行流水不能为空", 400);
        }
        Long tid = resolveTenantId(null);
        String actor = currentActor();
        LocalDateTime now = LocalDateTime.now();
        int imported = 0;
        int skipped = 0;
        for (BankStatementRowInput row : rows) {
            if (row == null || !StringUtils.hasText(row.bankAccountNo()) || !StringUtils.hasText(row.serialNo())
                    || row.amount() == null || row.amount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("银行流水缺少本方账号、流水号或正数金额", 400);
            }
            String acct = row.bankAccountNo().trim();
            String serial = row.serialNo().trim();
            if (mapper.countBankStatementBySerial(tid, acct, serial) > 0L) {
                skipped++;
                continue;
            }
            String dir = "IN".equalsIgnoreCase(row.direction()) ? "IN" : "OUT";
            FinBankStatement st = new FinBankStatement();
            st.setTenantId(tid);
            st.setBankAccountNo(acct);
            st.setBankName(row.bankName());
            st.setTxDate(row.txDate() == null ? LocalDate.now() : row.txDate());
            st.setSerialNo(serial);
            st.setDirection(dir);
            st.setAmount(scale2(row.amount()));
            st.setCounterpartyName(row.counterpartyName());
            st.setCounterpartyAccount(row.counterpartyAccount());
            st.setPurpose(row.purpose());
            st.setMatchStatus("UNMATCHED");
            st.setCreateBy(actor);
            st.setUpdateBy(actor);
            st.setCreateTime(now);
            st.setUpdateTime(now);
            mapper.insertBankStatement(st);
            imported++;
        }
        return new BankImportResultVO(imported, skipped);
    }

    @Audit(name = "银行流水自动勾稽对账", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public BankAutoMatchResultVO autoMatchStatements() {
        Long tid = resolveTenantId(null);
        List<FinBankStatement> unmatched = mapper.selectBankStatements(tid, "UNMATCHED", null, null, null, 300);
        if (unmatched == null || unmatched.isEmpty()) {
            return new BankAutoMatchResultVO(0, 0);
        }
        List<FinAccountingMapper.PaymentMatchCandidate> payments = mapper.selectPaidPaymentsForMatch(tid);
        List<FinAccountingMapper.PaymentMatchCandidate> safePayments = payments == null ? List.of() : payments;
        String actor = currentActor();
        LocalDateTime now = LocalDateTime.now();
        int matched = 0;

        for (FinBankStatement st : unmatched) {
            if (!"OUT".equalsIgnoreCase(st.getDirection())) {
                continue;
            }
            FinAccountingMapper.PaymentMatchCandidate hit = findMatchingPayment(st, safePayments);
            if (hit != null) {
                FinVoucher voucher = mapper.selectVoucherBySource(tid, "OA_PAYMENT", hit.paymentId());
                mapper.markBankStatementMatched(
                        tid, st.getStatementId(), "MATCHED", "OA_PAYMENT",
                        hit.paymentId(), hit.paymentNo(),
                        voucher == null ? null : voucher.getVoucherId(),
                        actor, now);
                matched++;
            }
        }
        return new BankAutoMatchResultVO(matched, Math.max(0, unmatched.size() - matched));
    }

    public static FinAccountingMapper.PaymentMatchCandidate findMatchingPayment(
            FinBankStatement st,
            List<FinAccountingMapper.PaymentMatchCandidate> candidates) {
        if (st == null || candidates == null || candidates.isEmpty()) {
            return null;
        }
        // 规则1：银行回单流水号精确匹配
        if (StringUtils.hasText(st.getSerialNo())) {
            for (FinAccountingMapper.PaymentMatchCandidate c : candidates) {
                if (StringUtils.hasText(c.bankSerialNo()) && st.getSerialNo().trim().equalsIgnoreCase(c.bankSerialNo().trim())) {
                    return c;
                }
            }
        }
        // 规则2：金额完全一致且收款方户名匹配
        BigDecimal amt = scale2(st.getAmount());
        String cp = st.getCounterpartyName() == null ? "" : st.getCounterpartyName().trim();
        for (FinAccountingMapper.PaymentMatchCandidate c : candidates) {
            if (c.amount() != null && scale2(c.amount()).compareTo(amt) == 0
                    && StringUtils.hasText(cp) && StringUtils.hasText(c.payeeName())
                    && (c.payeeName().contains(cp) || cp.contains(c.payeeName()))) {
                return c;
            }
        }
        return null;
    }

    @Audit(name = "人工认领银行对账流水", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public FinBankStatementVO claimStatement(Long statementId, BankClaimRequest req) {
        if (req == null || !StringUtils.hasText(req.bizType())) {
            throw new ServiceException("认领业务类型不能为空", 400);
        }
        Long tid = resolveTenantId(null);
        FinBankStatement st = mapper.selectBankStatementById(tid, statementId);
        if (st == null) {
            throw new ServiceException("银行流水不存在", 404);
        }
        Long voucherId = st.getMatchedVoucherId();
        if (Boolean.TRUE.equals(req.generateVoucher())) {
            ensureDefaultAccounts(tid);
            String counterAccount = StringUtils.hasText(req.accountCode())
                    ? req.accountCode().trim()
                    : ("IN".equalsIgnoreCase(st.getDirection()) ? "1122" : "2202");
            BigDecimal amt = scale2(st.getAmount());
            String summary = "银行流水认领-" + st.getSerialNo() + "-" + (st.getCounterpartyName() == null ? "" : st.getCounterpartyName());
            List<VoucherLineInput> lines = "IN".equalsIgnoreCase(st.getDirection())
                    ? List.of(
                            new VoucherLineInput("1002", summary, amt, BigDecimal.ZERO, "NONE", null, null),
                            new VoucherLineInput(counterAccount, summary, BigDecimal.ZERO, amt, "NONE", null, st.getCounterpartyName()))
                    : List.of(
                            new VoucherLineInput(counterAccount, summary, amt, BigDecimal.ZERO, "NONE", null, st.getCounterpartyName()),
                            new VoucherLineInput("1002", summary, BigDecimal.ZERO, amt, "NONE", null, null));
            FinVoucherVO created = createVoucherForTenant(tid, new VoucherCreateRequest(
                    st.getTxDate(), "IN".equalsIgnoreCase(st.getDirection()) ? "收" : "付",
                    summary, "BANK_RECON", st.getStatementId(), st.getSerialNo(), true, lines));
            voucherId = created.voucherId();
        }
        LocalDateTime now = LocalDateTime.now();
        String actor = currentActor();
        mapper.markBankStatementMatched(
                tid, statementId, "MATCHED", req.bizType().trim().toUpperCase(Locale.ROOT),
                req.bizId(), req.bizNo(), voucherId, actor, now);
        return toBankVO(mapper.selectBankStatementById(tid, statementId));
    }

    private Long resolveTenantId(Long explicit) {
        if (explicit != null && explicit > 0) {
            return explicit;
        }
        Long tid = TenantContext.getTenantId();
        if (tid != null && tid > 0) {
            return tid;
        }
        tid = UserContext.getTenantId();
        return tid == null ? 100000L : tid;
    }

    private String currentActor() {
        String name = UserContext.getUserName();
        return StringUtils.hasText(name) ? name : "system";
    }

    private static BigDecimal scale2(BigDecimal v) {
        return v == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : v.setScale(2, RoundingMode.HALF_UP);
    }

    private static FinAccountVO toAccountVO(FinAccount a) {
        return new FinAccountVO(a.getAccountId(), a.getAccountCode(), a.getAccountName(), a.getAccountType(),
                a.getBalanceDirection(), a.getParentCode(), a.getLevelNo(), a.getAuxiliaryType(),
                Integer.valueOf(1).equals(a.getIsLeaf()), a.getStatus());
    }

    private static FinVoucherLineVO toLineVO(FinVoucherLine l) {
        return new FinVoucherLineVO(l.getLineId(), l.getLineNo(), l.getAccountCode(), l.getAccountName(),
                l.getSummary(), scale2(l.getDebitAmount()), scale2(l.getCreditAmount()),
                l.getAuxType(), l.getAuxId(), l.getAuxName());
    }

    private static FinVoucherVO toVoucherVO(FinVoucher v, List<FinVoucherLineVO> lines) {
        return new FinVoucherVO(v.getVoucherId(), v.getVoucherNo(), v.getPeriodMonth(), v.getVoucherDate(),
                v.getVoucherWord(), v.getSummary(), v.getSourceType(), v.getSourceId(), v.getSourceNo(),
                scale2(v.getTotalDebit()), scale2(v.getTotalCredit()), v.getStatus(),
                v.getPostedBy(), v.getPostedTime(), v.getReversedVoucherId(), lines);
    }

    private static FinApVO toApVO(FinApLedger ap, LocalDate today) {
        long overdue = (!"PAID".equalsIgnoreCase(ap.getStatus()) && ap.getDueDate() != null && today.isAfter(ap.getDueDate()))
                ? ChronoUnit.DAYS.between(ap.getDueDate(), today) : 0L;
        return new FinApVO(ap.getApId(), ap.getApNo(), ap.getSupplierId(), ap.getSupplierName(),
                ap.getSourceType(), ap.getSourceId(), ap.getSourceNo(), ap.getInvoiceId(),
                ap.getBillDate(), ap.getDueDate(), scale2(ap.getTotalAmount()), scale2(ap.getPaidAmount()),
                scale2(ap.getUnpaidAmount()), ap.getCurrency(), ap.getStatus(), overdue, ap.getRemark());
    }

    private static FinBankStatementVO toBankVO(FinBankStatement st) {
        return new FinBankStatementVO(st.getStatementId(), st.getBankAccountNo(), st.getBankName(), st.getTxDate(),
                st.getSerialNo(), st.getDirection(), scale2(st.getAmount()), st.getCounterpartyName(),
                st.getCounterpartyAccount(), st.getPurpose(), st.getMatchStatus(), st.getMatchedBizType(),
                st.getMatchedBizId(), st.getMatchedBizNo(), st.getMatchedVoucherId(),
                st.getMatchedBy(), st.getMatchedTime());
    }
}
