package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.redis.lock.DistributedLock;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.BizPaymentRequest;
import com.cloudflow.oa.domain.OaInvoice;
import com.cloudflow.oa.domain.dto.BusinessRuleDTO;
import com.cloudflow.oa.domain.dto.PaymentConfirmPaidRequest;
import com.cloudflow.oa.domain.vo.MonthlyAmountStatVO;
import com.cloudflow.oa.domain.vo.PurchaseRequestVO;
import com.cloudflow.oa.mapper.BizPaymentRequestMapper;
import com.cloudflow.oa.mapper.BizPurchaseRequestMapper;
import com.cloudflow.oa.mapper.OaInvoiceMapper;
import com.cloudflow.oa.service.IOaBudgetService;
import com.cloudflow.oa.service.IPaymentRequestService;
import com.cloudflow.oa.service.OaHrPaymentService;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.service.PaymentSourceGuard;
import com.cloudflow.oa.util.OaAttachmentUrlUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 付款申请 Service 实现类
 */
@Slf4j
@Service
public class PaymentRequestServiceImpl extends ServiceImpl<BizPaymentRequestMapper, BizPaymentRequest>
        implements IPaymentRequestService {

    @Autowired
    private BizPurchaseRequestMapper purchaseRequestMapper;

    @Autowired
    private IOaBudgetService oaBudgetService;

    @Autowired
    private OaWorkflowBridgeService oaWorkflowBridgeService;

    @Autowired
    private OaHrPaymentService hrPayments;

    @Autowired(required = false)
    private OaInvoiceMapper oaInvoiceMapper;

    @Autowired(required = false)
    private OaBusinessRuleService oaBusinessRuleService;

    @Autowired(required = false)
    private com.cloudflow.oa.finance.service.FinAccountingService finAccountingService;

    @Override
    public Page<BizPaymentRequest> queryPage(Integer pageNum, Integer pageSize, String status, String paymentType, Long userId) {
        return (Page<BizPaymentRequest>) baseMapper.selectPageByDataScope(
                new Page<>(pageNum, pageSize), status, paymentType, userId, DataScopeUtils.listScope());
    }

    @Override
    public BizPaymentRequest getAccessiblePayment(Long id) {
        Long tenantId = UserContext.getTenantId();
        if (id == null || tenantId == null) {
            throw new ServiceException("付款申请不存在或无权访问", 403);
        }
        BizPaymentRequest payment = baseMapper.selectByIdWithDataScope(id, tenantId, DataScopeUtils.listScope());
        if (payment == null || !tenantId.equals(payment.getTenantId()) || !Integer.valueOf(0).equals(payment.getDeleted())) {
            throw new ServiceException("付款申请不存在或无权访问", 403);
        }
        return payment;
    }

    @Override
    public List<BizPaymentRequest> listForExport(String status, String paymentType, Long userId) {
        return baseMapper.selectListByDataScope(status, paymentType, userId, DataScopeUtils.listScope());
    }

    @Override
    public String generatePaymentNo() {
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Integer maxSeq = baseMapper.getTodayMaxSeq();
        int nextSeq = (maxSeq == null ? 0 : maxSeq) + 1;
        return String.format("FK%s%04d", today, nextSeq);
    }

    @Override
    @Audit(name = "创建付款申请", spel = "#payment", diff = true, highRisk = true)
    public boolean createPayment(BizPaymentRequest payment) {
        PaymentSourceGuard.ordinary(payment);
        PaymentSourceGuard.amount(payment.getAmount());
        normalizePaymentAttachment(payment);
        return save(payment);
    }

    @Override
    @Audit(name = "更新付款申请", spel = "#payment", oldVal = "@paymentRequestServiceImpl.getById(#payment.id)", diff = true, highRisk = true)
    public boolean updatePayment(BizPaymentRequest payment) {
        PaymentSourceGuard.ordinary(payment);
        if (payment.getAmount() != null) {
            PaymentSourceGuard.amount(payment.getAmount());
        }
        normalizePaymentAttachment(payment);
        return updateById(payment);
    }

    @Override
    public boolean updateById(BizPaymentRequest payment) {
        PaymentSourceGuard.ordinary(payment);
        if (payment.getId() == null) {
            throw new IllegalArgumentException("缺少付款申请编号");
        }
        BizPaymentRequest existing = getById(payment.getId());
        if (existing == null) {
            return false;
        }
        PaymentSourceGuard.ordinary(existing);
        if (payment.getUpdateBy() == null) {
            String username = UserContext.getUserName();
            payment.setUpdateBy(StringUtils.hasText(username) ? username : "system");
        }
        if (payment.getUpdateTime() == null) {
            payment.setUpdateTime(LocalDateTime.now());
        }
        boolean updated = baseMapper.updateOrdinaryPayment(payment) == 1;
        if (updated && payment.getVersion() != null) {
            payment.setVersion(payment.getVersion() + 1);
        }
        return updated;
    }

    @Override
    @Audit(name = "删除付款申请", spel = "#ids", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public boolean removePayments(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        Long tenantId = requireTenantId();
        String operator = UserContext.getUserName();
        LocalDateTime now = LocalDateTime.now();
        boolean admin = isAdmin();
        for (Long id : ids) {
            if (id == null) {
                continue;
            }
            BizPaymentRequest existing = baseMapper.selectForUpdate(id, tenantId);
            if (existing == null || !tenantId.equals(existing.getTenantId()) || !Integer.valueOf(0).equals(existing.getDeleted())) {
                throw new ServiceException("付款申请不存在或无权访问", 403);
            }
            PaymentSourceGuard.ordinary(existing);
            if (!admin) {
                DataScopeUtils.assertOwnership(existing, BizPaymentRequest::getUserId, "付款申请");
            }
            if (!Set.of("DRAFT", "REJECTED").contains(existing.getStatus())) {
                throw new IllegalArgumentException("只有草稿或已驳回状态的付款申请可以删除");
            }
            int updated = baseMapper.softDeleteByTenantAndStatus(id, tenantId, operator, now);
            if (updated <= 0) {
                throw new IllegalStateException("付款申请删除失败: " + id);
            }
            if (StringUtils.hasText(existing.getBudgetSubjectCode())
                    && existing.getAmount() != null
                    && existing.getAmount().signum() > 0) {
                oaBudgetService.releaseBudget(
                        OaBusinessTypes.PAYMENT_REQUEST,
                        existing.getId(),
                        existing.getPaymentNo(),
                        existing.getDeptId(),
                        existing.getDeptName(),
                        existing.getProjectId(),
                        existing.getProjectName(),
                        existing.getBudgetSubjectCode(),
                        existing.getBudgetSubjectName(),
                        existing.getAmount(),
                        "删除付款申请释放预算");
            }
        }
        return true;
    }

    @Override
    @Audit(name = "提交付款申请", spel = "#id", oldVal = "@paymentRequestServiceImpl.getById(#id)", diff = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    @DistributedLock(key = "'payment:' + #id + ':submit'")
    public boolean submitPayment(Long id) {
        BizPaymentRequest payment = getById(id);
        if (payment == null) {
            return false;
        }
        PaymentSourceGuard.ordinary(payment);
        if (!Set.of("DRAFT", "REJECTED").contains(payment.getStatus())) {
            throw new IllegalArgumentException("只有草稿或已驳回状态的付款申请可以提交");
        }
        normalizePaymentAttachment(payment);

        if (!StringUtils.hasText(payment.getDeptName())) {
            payment.setDeptName(UserContext.getDeptName());
        }
        if (payment.getDeptId() == null) {
            payment.setDeptId(UserContext.getDeptId());
        }
        if (!StringUtils.hasText(payment.getUserName())) {
            payment.setUserName(UserContext.getUserName());
        }
        if (payment.getUserId() == null) {
            payment.setUserId(UserContext.getUserId());
        }
        reserveBudget(payment);

        Map<String, Object> variables = new HashMap<>();
        variables.put("paymentId", payment.getId());
        variables.put("paymentNo", payment.getPaymentNo());
        variables.put("amount", payment.getAmount());
        variables.put("userId", payment.getUserId());
        variables.put("userName", payment.getUserName());
        variables.put("paymentType", payment.getPaymentType());
        variables.put("payeeName", payment.getPayeeName());
        variables.put("payeeAccount", payment.getPayeeAccount());
        variables.put("payeeBank", payment.getPayeeBank());
        variables.put("reason", payment.getReason());
        variables.put("deptName", payment.getDeptName());

        String reservation = oaWorkflowBridgeService.submitApproval(
                OaBusinessTypes.PAYMENT_REQUEST,
                payment.getId(),
                payment.getPaymentNo(),
                "payment_request",
                variables);

        payment.setStatus("APPROVING");
        payment.setInstanceId(reservation);
        payment.setUpdateBy(UserContext.getUserName());
        payment.setUpdateTime(LocalDateTime.now());
        updatePurchasePaymentStatus(payment.getId(), "APPROVING");
        boolean updated = updateById(payment);
        if (!updated) {
            throw new IllegalStateException("付款申请提交失败，记录可能已被修改: " + id);
        }
        return true;
    }

    @Override
    @Audit(name = "确认付款", spel = "#id", oldVal = "@paymentRequestServiceImpl.getById(#id)", diff = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    @DistributedLock(key = "'payment:' + #id + ':confirm'", waitMs = 500, leaseMs = 15000)
    public boolean confirmPaid(Long id) {
        return confirmPaid(id, null);
    }

    @Override
    @Audit(name = "确认付款", spel = "#id", oldVal = "@paymentRequestServiceImpl.getById(#id)", diff = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    @DistributedLock(key = "'payment:' + #id + ':confirm'", waitMs = 500, leaseMs = 15000)
    public boolean confirmPaid(Long id, PaymentConfirmPaidRequest request) {
        BizPaymentRequest payment = getById(id);
        if (payment != null && payment.getSourceBizType() != null) {
            return hrPayments.confirmPaid(id);
        }
        if (payment == null || !Integer.valueOf(0).equals(payment.getDeleted())) {
            throw new IllegalArgumentException("付款申请不存在");
        }
        if (!"APPROVED".equals(payment.getStatus())) {
            throw new IllegalArgumentException("只有审批通过的付款申请才能确认付款");
        }
        validateInputInvoiceBeforePay(payment);
        if (request != null) {
            if (StringUtils.hasText(request.getBankSerialNo())) {
                String serialNo = request.getBankSerialNo().trim();
                if (serialNo.length() > 64) {
                    throw new IllegalArgumentException("银行回单流水号长度不能超过64位");
                }
                payment.setBankSerialNo(serialNo);
            }
            if (StringUtils.hasText(request.getReceiptVoucherUrl())) {
                payment.setReceiptVoucherUrl(
                        OaAttachmentUrlUtils.normalizeMultiAttachmentUrls(request.getReceiptVoucherUrl(), "打款回单凭证")
                );
            }
        }
        LocalDateTime now = LocalDateTime.now();
        payment.setStatus("PAID");
        payment.setPaidTime(now);
        payment.setUpdateBy(UserContext.getUserName());
        payment.setUpdateTime(now);
        boolean updated = updateById(payment);
        if (updated) {
            updatePurchasePaymentStatus(id, "PAID");
            writeoffPaymentBudget(payment);
            if (finAccountingService != null) {
                finAccountingService.generateForPaymentRequest(payment);
            }
        }
        return updated;
    }

    private void validateInputInvoiceBeforePay(BizPaymentRequest payment) {
        if (oaInvoiceMapper == null) {
            return;
        }
        List<OaInvoice> linkedInvoices = oaInvoiceMapper.selectByPaymentRequestId(payment.getId());
        List<OaInvoice> safeInvoices = linkedInvoices == null ? List.of() : linkedInvoices;
        List<OaInvoice> activeValid = safeInvoices.stream()
                .filter(inv -> inv != null && !Integer.valueOf(1).equals(inv.getDeleted()) && !"VOID".equalsIgnoreCase(inv.getStatus()))
                .toList();
        if (!safeInvoices.isEmpty() && activeValid.isEmpty()) {
            throw new IllegalArgumentException("关联进项发票均已作废，请重新关联有效发票后再确认打款");
        }
        boolean requireInvoice = false;
        if (oaBusinessRuleService != null) {
            BusinessRuleDTO rule = oaBusinessRuleService.findEffectiveOptional("oa.payment.require.invoice");
            if (rule != null && !Integer.valueOf(0).equals(rule.getEnabled()) && "BLOCK".equalsIgnoreCase(rule.getEffect())) {
                requireInvoice = true;
            }
        }
        if (requireInvoice) {
            BigDecimal validTotal = activeValid.stream()
                    .filter(inv -> !StringUtils.hasText(inv.getInvoiceDirection()) || "INPUT".equalsIgnoreCase(inv.getInvoiceDirection()))
                    .map(inv -> inv.getGrossAmount() == null ? BigDecimal.ZERO : inv.getGrossAmount())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal minRequired = payment.getAmount() == null
                    ? BigDecimal.ZERO
                    : payment.getAmount().multiply(new BigDecimal("0.98"));
            if (activeValid.isEmpty() || validTotal.compareTo(minRequired) < 0) {
                throw new IllegalArgumentException("财务控票拦截：请先绑定足额有效进项发票后再确认打款");
            }
        }
    }

    @Override
    public List<MonthlyAmountStatVO> getMonthlyPaymentByDept(String month) {
        return baseMapper.selectMonthlyPaymentByDept(month).stream()
                .map(row -> {
                    Object deptVal = row.get("dept_name");
                    Object totalVal = row.get("total_amount");
                    Object countVal = row.get("payment_count");
                    String deptName = deptVal == null ? null : String.valueOf(deptVal);
                    BigDecimal totalAmount = totalVal == null ? BigDecimal.ZERO
                            : (totalVal instanceof BigDecimal bd ? bd : new BigDecimal(String.valueOf(totalVal)));
                    Integer paymentCount = countVal == null ? 0
                            : (countVal instanceof Number num ? num.intValue() : Integer.valueOf(String.valueOf(countVal)));
                    return MonthlyAmountStatVO.ofPaymentByDept(deptName, totalAmount, paymentCount);
                })
                .toList();
    }

    private void normalizePaymentAttachment(BizPaymentRequest payment) {
        if (payment == null) {
            throw new IllegalArgumentException("付款申请不能为空");
        }
        payment.setAttachmentUrl(
                OaAttachmentUrlUtils.normalizeMultiAttachmentUrls(payment.getAttachmentUrl(), "付款申请附件")
        );
    }

    private void updatePurchasePaymentStatus(Long paymentRequestId, String paymentStatus) {
        if (paymentRequestId == null || !StringUtils.hasText(paymentStatus)) {
            return;
        }
        purchaseRequestMapper.updatePaymentStatusByPaymentRequestId(
                paymentRequestId,
                paymentStatus,
                UserContext.getUserName(),
                LocalDateTime.now());
    }

    private void reserveBudget(BizPaymentRequest payment) {
        PurchaseRequestVO linkedPurchase = purchaseRequestMapper.selectWithItemsByPaymentRequestId(payment.getId());
        if (linkedPurchase != null && !OaBudgetSubjectAggregator.aggregatePurchase(linkedPurchase).isEmpty()) {
            log.info("付款申请关联采购单已预占预算，跳过重复预占: paymentId={}, purchaseId={}",
                    payment.getId(), linkedPurchase.getId());
            return;
        }
        oaBudgetService.reserveBudget(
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
                "付款提交占用预算"
        );
    }

    private void writeoffPaymentBudget(BizPaymentRequest payment) {
        PurchaseRequestVO linkedPurchase = purchaseRequestMapper.selectWithItemsByPaymentRequestId(payment.getId());
        if (linkedPurchase != null) {
            List<OaBudgetSubjectAggregator.SubjectBucket> purchaseBuckets = OaBudgetSubjectAggregator.aggregatePurchase(linkedPurchase);
            if (!purchaseBuckets.isEmpty()) {
                for (OaBudgetSubjectAggregator.SubjectBucket bucket : purchaseBuckets) {
                    oaBudgetService.writeoffBudget(
                            OaBusinessTypes.PURCHASE_REQUEST,
                            linkedPurchase.getId(),
                            linkedPurchase.getPurchaseNo(),
                            linkedPurchase.getDeptId(),
                            linkedPurchase.getDeptName(),
                            linkedPurchase.getProjectId(),
                            linkedPurchase.getProjectName(),
                            bucket.subjectCode(),
                            bucket.subjectName(),
                            bucket.amount(),
                            "采购付款确认核销预算"
                    );
                }
                return;
            }
        }
        oaBudgetService.writeoffBudget(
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
                "付款确认核销预算"
        );
    }

    private Long requireTenantId() {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId不能为空");
        }
        return tenantId;
    }

    private boolean isAdmin() {
        return UserContext.getRoles() != null
                && UserContext.getRoles().stream()
                .anyMatch(role -> "admin".equalsIgnoreCase(role)
                        || "platform_admin".equalsIgnoreCase(role)
                        || "super_admin".equalsIgnoreCase(role));
    }
}
