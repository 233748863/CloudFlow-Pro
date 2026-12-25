package com.cloudflow.crm.service.receivable;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.utils.IdUtils;
import com.cloudflow.crm.domain.CrmReceiptRecord;
import com.cloudflow.crm.domain.CrmReceivable;
import com.cloudflow.crm.exception.CrmBusinessException;
import com.cloudflow.crm.mapper.CrmReceiptRecordMapper;
import com.cloudflow.crm.mapper.CrmReceivableMapper;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.deal.CrmDealPolicy;
import com.cloudflow.crm.service.impl.CrmAuditTrail;
import com.cloudflow.crm.service.impl.CrmRecordSupport;
import com.cloudflow.crm.service.remote.CrmOaSupportHelper;
import com.cloudflow.crm.service.remote.RemoteOaCrmClient;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 分批/部分回款认领流水服务：登记单笔回款并原子更新应收计划的已收、未收金额与状态。
 */
@Service
@RequiredArgsConstructor
public class CrmReceiptRecordService {

    private static final Set<String> PAYMENT_METHODS = Set.of(
            "BANK_TRANSFER", "ALIPAY", "WECHAT", "CHECK", "OTHER");

    private final CrmReceivableAccessService access;
    private final CrmReceivableMapper receivableMapper;
    private final CrmReceiptRecordMapper receiptRecordMapper;
    private final CrmReceivableReceiptService receiptFacts;
    private final CrmOaSupportHelper oaSupport;
    private final ICrmCustomerService crmCustomerService;
    private final CrmAuditTrail auditTrail;

    @Audit(name = "登记分批回款记录", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public CrmReceiptRecord registerReceipt(Long receivableId, CrmReceiptRecord request) {
        CrmRecordSupport.require(request, "回款流水信息不能为空");
        CrmReceivable receivable = access.lockInScope(receivableId);
        Integer expectedVersion = request.getVersion() != null ? request.getVersion() : receivable.getVersion();
        CrmReceivableAmounts.version(receivable, expectedVersion);
        CrmReceivableAmounts.active(receivable);
        if (receivable.getInvoiceId() != null || !oaSupport.listInvoicesByReceivable(receivableId).isEmpty()) {
            throw new CrmBusinessException("回款计划已绑定发票，请在发票页面登记实际收款；CRM只查看到账结果");
        }
        BigDecimal receiptAmount = CrmReceivableAmounts.positive(request.getAmount(), "本次回款金额");
        BigDecimal currentReceived = CrmReceivableAmounts.received(receivable);
        BigDecimal remaining = CrmReceivableAmounts.remaining(receivable);
        if (remaining.signum() <= 0) {
            throw new CrmBusinessException("当前应收款已全部回款");
        }
        if (receiptAmount.compareTo(remaining) > 0) {
            throw new CrmBusinessException("本次回款金额不能超过剩余未收金额");
        }
        LocalDate receiptDate = CrmReceivableAmounts.date(request.getReceiptDate());
        String currency = resolveCurrency(receivable);

        String paymentMethod = CrmRecordSupport.code(
                request.getPaymentMethod(), "BANK_TRANSFER", PAYMENT_METHODS, "收款方式");
        String voucherNo = StringUtils.hasText(request.getVoucherNo())
                ? CrmRecordSupport.text(request.getVoucherNo(), 100, "凭证号") : null;
        String remark = StringUtils.hasText(request.getRemark())
                ? CrmRecordSupport.text(request.getRemark(), 500, "回款备注") : null;
        String receiptNo = StringUtils.hasText(request.getReceiptNo())
                ? CrmRecordSupport.text(request.getReceiptNo(), 50, "回款流水号")
                : "RC" + IdUtils.simpleUUID();

        CrmReceiptRecord record = new CrmReceiptRecord();
        record.setReceivableId(receivable.getReceivableId());
        record.setCustomerId(receivable.getCustomerId());
        record.setContractId(receivable.getContractId());
        record.setReceiptNo(receiptNo);
        record.setAmount(receiptAmount);
        record.setCurrency(currency);
        record.setReceiptDate(receiptDate);
        record.setPaymentMethod(paymentMethod);
        record.setVoucherNo(voucherNo);
        record.setInvoiceId(receivable.getInvoiceId());
        record.setStatus("CONFIRMED");
        Long operatorId = UserContext.getUserId();
        record.setOwnerId(operatorId != null && operatorId > 0 ? operatorId : receivable.getOwnerId());
        record.setOwnerName(CrmRecordSupport.userName());
        record.setRemark(remark);
        CrmRecordSupport.create(record, "receiptId");
        CrmRecordSupport.saved(receiptRecordMapper.insert(record));

        receiptFacts.recordReceipt(receivable, receiptAmount, receiptDate, "PARTIAL_RECEIPT", remark);
        BigDecimal newReceived = currentReceived.add(receiptAmount);
        CrmReceivableAmounts.apply(receivable, newReceived, receiptDate);
        CrmRecordSupport.touch(receivable);
        CrmRecordSupport.saved(receivableMapper.writeSettlement(receivable, expectedVersion));
        crmCustomerService.refreshHealth(receivable.getCustomerId());

        auditTrail.record("CRM_RECEIPT_RECORD", "CRM_RECEIVABLE:" + receivableId,
                "流水=" + record.getReceiptNo() + ",本次到账=" + receiptAmount.toPlainString()
                        + ",累计到账=" + receivable.getReceivedAmount().toPlainString()
                        + ",剩余未收=" + receivable.getOutstandingAmount().toPlainString()
                        + ",状态=" + receivable.getStatus(), true);
        return record;
    }

    @Transactional(readOnly = true)
    public List<CrmReceiptRecord> listByReceivableId(Long receivableId) {
        CrmReceivable receivable = access.read(receivableId);
        return receiptRecordMapper.selectByReceivableId(receivable.getTenantId(), receivable.getReceivableId());
    }

    private String resolveCurrency(CrmReceivable receivable) {
        if (receivable.getContractId() == null) {
            return CrmDealPolicy.currency("CNY");
        }
        RemoteOaCrmClient.ContractVO contract = oaSupport.getContract(receivable.getContractId());
        if (contract == null || !Objects.equals(contract.getTenantId(), receivable.getTenantId())) {
            throw new CrmBusinessException("关联合同不存在或不可访问");
        }
        return CrmDealPolicy.currency(contract.getCurrency());
    }
}
