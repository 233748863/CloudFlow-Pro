package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.oa.domain.OaInvoice;
import com.cloudflow.oa.domain.OaInvoiceWriteoff;
import com.cloudflow.oa.mapper.BizExpenseClaimMapper;
import com.cloudflow.oa.mapper.BizPaymentRequestMapper;
import com.cloudflow.oa.mapper.OaContractMapper;
import com.cloudflow.oa.mapper.OaInvoiceMapper;
import com.cloudflow.oa.mapper.OaInvoiceWriteoffMapper;
import com.cloudflow.oa.service.IOaInvoiceService;
import com.cloudflow.oa.mapper.OaInvoiceReceiptMapper;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.oa.event.InvoiceWriteoffEvent;
import com.cloudflow.oa.event.InvoiceVoidEvent;
import com.cloudflow.oa.event.InvoiceBoundEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class OaInvoiceServiceImpl extends ServiceImpl<OaInvoiceMapper, OaInvoice> implements IOaInvoiceService {

    private final OaInvoiceWriteoffMapper invoiceWriteoffMapper;
    private final BizExpenseClaimMapper expenseClaimMapper;
    private final BizPaymentRequestMapper paymentRequestMapper;
    private final OaContractMapper contractMapper;
    private final OaInvoiceReceiptService receipts;
    private final OutboxPublisher outboxPublisher;
    private final ObjectMapper objectMapper;
    private final OaProjectAccountingService projectAccounting;

    @Override
    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public PageResult<com.cloudflow.oa.domain.vo.InvoiceVO> queryPage(OaInvoice query, PageQuery pageQuery) {
        return queryPage(query, null, pageQuery);
    }

    @Override
    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public PageResult<com.cloudflow.oa.domain.vo.InvoiceVO> queryPage(OaInvoice query, String keyword, PageQuery pageQuery) {
        Page<OaInvoice> result = baseMapper.selectInvoicePage(
                pageQuery.build(),
                StringUtils.hasText(query.getInvoiceDirection()) ? query.getInvoiceDirection() : null,
                StringUtils.hasText(keyword) ? keyword : null,
                StringUtils.hasText(query.getInvoiceCode()) ? query.getInvoiceCode() : null,
                StringUtils.hasText(query.getInvoiceNo()) ? query.getInvoiceNo() : null,
                StringUtils.hasText(query.getStatus()) ? query.getStatus() : null,
                query.getReceivableId(),
                query.getCustomerId());
        List<com.cloudflow.oa.domain.vo.InvoiceVO> items = result.getRecords().stream()
                .map(com.cloudflow.oa.domain.vo.InvoiceVO::from)
                .peek(this::summarize)
                .toList();
        return PageResult.of(items, result.getTotal(), (int) result.getCurrent(), (int) result.getSize());
    }

    @Override
    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public com.cloudflow.oa.domain.vo.InvoiceVO getInvoiceInfo(Long invoiceId) {
        OaInvoice invoice = requireInvoice(invoiceId);
        com.cloudflow.oa.domain.vo.InvoiceVO vo = com.cloudflow.oa.domain.vo.InvoiceVO.from(invoice);
        summarize(vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public boolean createInvoice(OaInvoice invoice) {
        validateInvoice(invoice);
        if (invoice.getInvoiceId() != null || invoice.getReceivableId() != null
                || StringUtils.hasText(invoice.getStatus()) && !"REGISTERED".equals(invoice.getStatus()))
            throw new IllegalArgumentException("新增发票不能指定ID、回款绑定或核销结果，请使用专用操作");
        Long tenantId = resolveTenantId();
        if (baseMapper.countActiveByCodeAndNo(tenantId, invoice.getInvoiceCode(), invoice.getInvoiceNo(), null) > 0) {
            throw new IllegalArgumentException("发票代码与号码已存在，请勿重复录入");
        }
        LocalDateTime now = LocalDateTime.now();
        invoice.setTenantId(tenantId);
        invoice.setStatus(StringUtils.hasText(invoice.getStatus()) ? invoice.getStatus() : "REGISTERED");
        invoice.setVerifiedFlag(0);
        invoice.setVerifyTime(null);
        invoice.setDeleted(0);
        invoice.setDeleteToken(0L);
        invoice.setVersion(0);
        invoice.setCreateBy(resolveUserName());
        invoice.setCreateTime(now);
        invoice.setUpdateBy(resolveUserName());
        invoice.setUpdateTime(now);
        boolean saved = save(invoice);
        if (saved) projectAccounting.refreshContract(invoice.getContractId());
        return saved;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    @Audit(name = "更新发票", diff = true, highRisk = true)
    public boolean updateInvoice(OaInvoice invoice) {
        if (invoice == null || invoice.getInvoiceId() == null) {
            throw new IllegalArgumentException("发票ID不能为空");
        }
        Locked locked = lockInvoice(invoice.getInvoiceId());
        OaInvoice previous = locked.invoice();
        requireVersion(previous, invoice.getVersion());
        validateInvoice(invoice);
        if (locked.receivable() != null && !"VOID".equals(previous.getStatus()))
            previous.setStatus(OaInvoiceReceiptService.status(receipts.projected(locked.receivable()), previous.getGrossAmount()));
        if (invoice.getReceivableId() != null && !Objects.equals(invoice.getReceivableId(), previous.getReceivableId())
                || invoice.getExpenseClaimId() != null && !Objects.equals(invoice.getExpenseClaimId(), previous.getExpenseClaimId())
                || invoice.getPaymentRequestId() != null && !Objects.equals(invoice.getPaymentRequestId(), previous.getPaymentRequestId())
                || invoice.getStatus() != null && !Objects.equals(invoice.getStatus(), previous.getStatus()))
            throw new IllegalArgumentException("发票绑定、核销或作废结果不能通过普通编辑修改");
        if (previous.getReceivableId() != null || getWriteoffAmount(previous.getInvoiceId()).signum() > 0) {
            if (invoice.getGrossAmount().compareTo(previous.getGrossAmount()) != 0 || !Objects.equals(invoice.getInvoiceDirection(), previous.getInvoiceDirection())
                    || invoice.getCustomerId() != null && !Objects.equals(invoice.getCustomerId(), previous.getCustomerId())
                    || invoice.getContractId() != null && !Objects.equals(invoice.getContractId(), previous.getContractId()))
                throw new IllegalArgumentException("发票已有绑定或收款，不能更改金额、方向、客户或合同");
            invoice.setCustomerId(previous.getCustomerId()); invoice.setCustomerName(previous.getCustomerName());
            invoice.setContractId(previous.getContractId()); invoice.setContractNo(previous.getContractNo());
        }
        if (baseMapper.countActiveByCodeAndNo(resolveTenantId(), invoice.getInvoiceCode(), invoice.getInvoiceNo(), previous.getInvoiceId()) > 0) {
            throw new IllegalArgumentException("发票代码与号码已被其他有效发票占用");
        }
        invoice.setReceivableId(previous.getReceivableId()); invoice.setExpenseClaimId(previous.getExpenseClaimId());
        invoice.setPaymentRequestId(previous.getPaymentRequestId()); invoice.setStatus(previous.getStatus());
        invoice.setPurchaseId(previous.getPurchaseId());
        invoice.setVerifiedFlag(previous.getVerifiedFlag());
        invoice.setVerifyTime(previous.getVerifyTime());
        invoice.setDeleteToken(previous.getDeleteToken() == null ? 0L : previous.getDeleteToken());
        OaRecordSupport.update(invoice, previous);
        Long previousContractId = previous.getContractId();
        boolean updated = updateById(invoice);
        OaRecordSupport.saved(updated ? 1 : 0);
        if (updated) { projectAccounting.refreshContract(previousContractId); if (!java.util.Objects.equals(previousContractId, invoice.getContractId())) projectAccounting.refreshContract(invoice.getContractId()); }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public boolean bindInvoice(Long invoiceId, OaInvoice binding) {
        if (binding == null) throw new IllegalArgumentException("绑定信息不能为空");
        OaInvoice observed = requireInvoice(invoiceId);
        if (observed.getReceivableId() != null && !Objects.equals(observed.getReceivableId(), binding.getReceivableId()))
            throw new IllegalArgumentException("发票已绑定回款计划，不能直接更换或解除绑定");
        OaInvoiceReceiptMapper.Receivable receivable = receipts.lock(binding.getReceivableId());
        OaInvoice invoice = OaRecordSupport.active(baseMapper.lockById(invoiceId, resolveTenantId()));
        if ("VOID".equals(invoice.getStatus())) {
            throw new IllegalArgumentException("作废发票不能绑定业务单据");
        }
        if (invoice.getReceivableId() != null && !Objects.equals(invoice.getReceivableId(), binding.getReceivableId()))
            throw new IllegalArgumentException("发票已绑定其他回款计划");
        if (receivable != null && Objects.equals(invoice.getReceivableId(), binding.getReceivableId())) return true;
        if (getWriteoffAmount(invoiceId).signum() > 0) throw new IllegalArgumentException("发票已有核销记录，不能更换业务绑定");
        Long previousContractId = invoice.getContractId();
        BigDecimal receivedBefore = receivable == null ? BigDecimal.ZERO : receipts.projected(receivable);
        if (receivable != null || "OUTPUT".equals(invoice.getInvoiceDirection())) receipts.bind(invoice, binding, receivable);
        else {
            invoice.setCustomerId(binding.getCustomerId()); invoice.setCustomerName(binding.getCustomerName());
            invoice.setContractId(binding.getContractId()); invoice.setContractNo(binding.getContractNo());
            invoice.setExpenseClaimId(binding.getExpenseClaimId()); invoice.setPaymentRequestId(binding.getPaymentRequestId());
            if (binding.getPurchaseId() != null) {
                invoice.setPurchaseId(binding.getPurchaseId());
            }
        }
        if ("REGISTERED".equals(invoice.getStatus())) {
            invoice.setStatus("BOUND");
        }
        invoice.setUpdateBy(resolveUserName());
        invoice.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(invoice);
        OaRecordSupport.saved(updated ? 1 : 0);
        if (updated) {
            receipts.publish(invoice, receivable, "BOUND", null, receivedBefore);
            syncRelatedBusinessStatus(invoice);

            // M1-7: 发布事件到 Outbox
            projectAccounting.refreshContract(previousContractId);
            if (!java.util.Objects.equals(previousContractId, invoice.getContractId())) projectAccounting.refreshContract(invoice.getContractId());
            InvoiceBoundEvent event = new InvoiceBoundEvent();
            event.setInvoiceId(invoice.getInvoiceId());
            event.setInvoiceCode(invoice.getInvoiceCode());
            event.setInvoiceNo(invoice.getInvoiceNo());
            event.setInvoiceDirection(invoice.getInvoiceDirection());
            event.setGrossAmount(invoice.getGrossAmount());
            event.setCustomerId(invoice.getCustomerId());
            event.setCustomerName(invoice.getCustomerName());
            event.setContractId(invoice.getContractId());
            event.setContractNo(invoice.getContractNo());
            event.setExpenseClaimId(invoice.getExpenseClaimId());
            event.setPaymentRequestId(invoice.getPaymentRequestId());
            event.setBoundAt(LocalDateTime.now());

            try {
                BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                        .eventType("INVOICE_BOUND")
                        .sourceModule("cloudflow-oa")
                        .sourceId(invoice.getInvoiceId())
                        .payload(objectMapper.writeValueAsString(event))
                        .build();
                outboxPublisher.publish(envelope);
            } catch (Exception failure) {
                throw new IllegalStateException("发票绑定事件保存失败，操作已回滚", failure);
            }
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public boolean writeoffInvoice(OaInvoiceWriteoff writeoff) {
        return writeoffInvoice(writeoff, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public boolean writeoffInvoice(OaInvoiceWriteoff writeoff, Integer invoiceVersion) {
        if (writeoff == null || writeoff.getInvoiceId() == null || writeoff.getWriteoffAmount() == null) {
            throw new IllegalArgumentException("核销信息不完整");
        }
        Locked locked = lockInvoice(writeoff.getInvoiceId());
        OaInvoice invoice = locked.invoice();
        requireVersion(invoice, invoiceVersion);
        if ("VOID".equals(invoice.getStatus())) {
            throw new IllegalArgumentException("作废发票不能继续核销");
        }
        if (defaultDecimal(writeoff.getWriteoffAmount()).compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("核销金额必须大于0");
        }
        writeoff.setWriteoffAmount(OaRecordSupport.decimal(writeoff.getWriteoffAmount(), 18, 2, false, "本次核销金额"));
        if (writeoff.getWriteoffId() != null) throw new IllegalArgumentException("新增核销不能指定记录ID");
        if (writeoff.getRemark() != null && writeoff.getRemark().length() > 500) throw new IllegalArgumentException("收款说明最多500字符");
        if (writeoff.getWriteoffDate() != null && writeoff.getWriteoffDate().isAfter(LocalDate.now())) throw new IllegalArgumentException("实际收款日期不能晚于今天");
        BigDecimal receivedBefore = locked.receivable() == null ? getWriteoffAmount(invoice.getInvoiceId()) : receipts.projected(locked.receivable());
        if (locked.receivable() != null) receipts.validateReceipt(invoice, writeoff, locked.receivable());
        else {
            if ("OUTPUT".equals(invoice.getInvoiceDirection()) || "CRM_RECEIVABLE".equals(writeoff.getBusinessType()))
                throw new IllegalArgumentException("请先绑定真实回款计划，再登记收款");
            Long target = "PAYMENT_REQUEST".equals(writeoff.getBusinessType()) ? invoice.getPaymentRequestId()
                    : "EXPENSE_CLAIM".equals(writeoff.getBusinessType()) ? invoice.getExpenseClaimId() : null;
            if (target == null || !Objects.equals(target, writeoff.getBusinessId())) throw new IllegalArgumentException("核销对象必须是发票已绑定的业务");
            if (receivedBefore.add(writeoff.getWriteoffAmount()).compareTo(invoice.getGrossAmount()) > 0)
                throw new IllegalArgumentException("核销金额超过发票剩余金额");
        }
        writeoff.setTenantId(resolveTenantId());
        writeoff.setWriteoffDate(writeoff.getWriteoffDate() == null ? LocalDate.now() : writeoff.getWriteoffDate());
        writeoff.setCreateBy(resolveUserName());
        writeoff.setCreateTime(LocalDateTime.now());
        OaRecordSupport.saved(invoiceWriteoffMapper.insert(writeoff));
        BigDecimal totalWriteoff = receivedBefore.add(writeoff.getWriteoffAmount());
        invoice.setStatus(totalWriteoff.compareTo(defaultDecimal(invoice.getGrossAmount())) >= 0 ? "WRITEOFF_FULL" : "WRITEOFF_PARTIAL");
        invoice.setUpdateBy(resolveUserName());
        invoice.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(invoice);
        OaRecordSupport.saved(updated ? 1 : 0);
        if (updated) {
            receipts.publish(invoice, locked.receivable(), "RECEIPT", writeoff, receivedBefore);
            syncRelatedBusinessStatus(invoice);

            // M1-7: 发布事件到 Outbox
            InvoiceWriteoffEvent event = new InvoiceWriteoffEvent();
            event.setInvoiceId(invoice.getInvoiceId());
            event.setInvoiceCode(invoice.getInvoiceCode());
            event.setInvoiceNo(invoice.getInvoiceNo());
            event.setInvoiceDirection(invoice.getInvoiceDirection());
            event.setGrossAmount(invoice.getGrossAmount());
            event.setWriteoffAmount(writeoff.getWriteoffAmount());
            event.setTotalWriteoffAmount(totalWriteoff);
            event.setStatus(invoice.getStatus());
            event.setWriteoffDate(writeoff.getWriteoffDate());
            event.setCustomerId(invoice.getCustomerId());
            event.setContractId(invoice.getContractId());
            event.setWriteoffAt(LocalDateTime.now());

            try {
                BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                        .eventType("INVOICE_WRITEOFF")
                        .sourceModule("cloudflow-oa")
                        .sourceId(invoice.getInvoiceId())
                        .payload(objectMapper.writeValueAsString(event))
                        .build();
                outboxPublisher.publish(envelope);
            } catch (Exception failure) {
                throw new IllegalStateException("发票收款事件保存失败，操作已回滚", failure);
            }
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public boolean voidInvoice(Long invoiceId, String remark) {
        Locked locked = lockInvoice(invoiceId);
        OaInvoice invoice = locked.invoice();
        if ("VOID".equals(invoice.getStatus())) return true;
        BigDecimal receivedBefore = locked.receivable() == null ? getWriteoffAmount(invoiceId) : receipts.projected(locked.receivable());
        invoice.setStatus("VOID");
        invoice.setRemark(remark);
        invoice.setUpdateBy(resolveUserName());
        invoice.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(invoice);
        OaRecordSupport.saved(updated ? 1 : 0);
        if (updated) {
            receipts.publish(invoice, locked.receivable(), "VOID", null, receivedBefore);
            syncRelatedBusinessStatus(invoice);

            // M1-7: 发布事件到 Outbox
            projectAccounting.refreshContract(invoice.getContractId());
            InvoiceVoidEvent event = new InvoiceVoidEvent();
            event.setInvoiceId(invoice.getInvoiceId());
            event.setInvoiceCode(invoice.getInvoiceCode());
            event.setInvoiceNo(invoice.getInvoiceNo());
            event.setInvoiceDirection(invoice.getInvoiceDirection());
            event.setGrossAmount(invoice.getGrossAmount());
            event.setRemark(remark);
            event.setCustomerId(invoice.getCustomerId());
            event.setContractId(invoice.getContractId());
            event.setVoidAt(LocalDateTime.now());

            try {
                BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                        .eventType("INVOICE_VOID")
                        .sourceModule("cloudflow-oa")
                        .sourceId(invoice.getInvoiceId())
                        .payload(objectMapper.writeValueAsString(event))
                        .build();
                outboxPublisher.publish(envelope);
            } catch (Exception failure) {
                throw new IllegalStateException("发票作废事件保存失败，操作已回滚", failure);
            }
        }
        return updated;
    }

    @Override
    @Audit(name = "发票验真", highRisk = true)
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public com.cloudflow.oa.domain.vo.InvoiceVO verifyInvoice(Long invoiceId, String verifyCode) {
        Locked locked = lockInvoice(invoiceId);
        OaInvoice invoice = locked.invoice();
        if ("VOID".equals(invoice.getStatus())) {
            throw new IllegalArgumentException("作废发票不能进行验真");
        }
        validateInvoice(invoice);
        String code = StringUtils.hasText(verifyCode) ? verifyCode.trim()
                : (StringUtils.hasText(invoice.getVerifyCode()) ? invoice.getVerifyCode().trim() : null);
        boolean isDigital20 = invoice.getInvoiceNo() != null && invoice.getInvoiceNo().matches("\\d{20}");
        if (!isDigital20 && !StringUtils.hasText(code)) {
            throw new IllegalArgumentException("非20位数电票验真必须提供校验码（至少6位）");
        }
        if (StringUtils.hasText(code) && !code.matches("[0-9A-Za-z]{6,32}")) {
            throw new IllegalArgumentException("发票校验码格式无效，需为6至32位数字或字母");
        }
        if (baseMapper.countActiveByCodeAndNo(resolveTenantId(), invoice.getInvoiceCode(), invoice.getInvoiceNo(), invoice.getInvoiceId()) > 0) {
            throw new IllegalArgumentException("检测到重复有效发票，验真未通过");
        }
        invoice.setVerifyCode(code);
        invoice.setVerifiedFlag(1);
        invoice.setVerifyTime(LocalDateTime.now());
        invoice.setUpdateBy(resolveUserName());
        invoice.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(invoice);
        OaRecordSupport.saved(updated ? 1 : 0);
        com.cloudflow.oa.domain.vo.InvoiceVO vo = com.cloudflow.oa.domain.vo.InvoiceVO.from(invoice);
        summarize(vo);
        return vo;
    }

    @Override
    public List<OaInvoiceWriteoff> listWriteoffHistory(Long invoiceId) {
        requireInvoice(invoiceId);
        return invoiceWriteoffMapper.selectByInvoiceIdOrdered(invoiceId);
    }

    @Override
    @Audit(name = "删除无绑定及收款的发票", highRisk = true)
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public boolean removeInvoices(List<Long> ids) {
        if (ids == null || ids.isEmpty() || ids.size() > 200 || ids.stream().anyMatch(id -> id == null || id <= 0))
            throw new IllegalArgumentException("请选择1至200条发票");
        for (Long id : ids.stream().distinct().sorted().toList()) {
            OaInvoice invoice = lockInvoice(id).invoice();
            if (!"REGISTERED".equals(invoice.getStatus()) || invoice.getReceivableId() != null || invoice.getExpenseClaimId() != null
                    || invoice.getPaymentRequestId() != null || getWriteoffAmount(id).signum() > 0)
                throw new IllegalArgumentException("发票已有绑定或收款，不能删除");
            OaRecordSupport.touch(invoice); OaRecordSupport.saved(baseMapper.removeLocked(invoice));
        }
        return true;
    }

    private void validateInvoice(OaInvoice invoice) {
        if (invoice == null) {
            throw new IllegalArgumentException("发票不能为空");
        }
        if (!Set.of("INPUT", "OUTPUT").contains(invoice.getInvoiceDirection() == null ? "" : invoice.getInvoiceDirection())) {
            throw new IllegalArgumentException("发票方向不能为空");
        }
        if (!StringUtils.hasText(invoice.getInvoiceCode()) || !StringUtils.hasText(invoice.getInvoiceNo())) {
            throw new IllegalArgumentException("发票代码和号码不能为空");
        }
        invoice.setInvoiceCode(invoice.getInvoiceCode().trim());
        invoice.setInvoiceNo(invoice.getInvoiceNo().trim());
        if (!invoice.getInvoiceNo().matches("[0-9A-Za-z-]{4,32}")) {
            throw new IllegalArgumentException("发票号码格式无效");
        }
        if (invoice.getGrossAmount() == null) {
            invoice.setGrossAmount(BigDecimal.ZERO);
        }
        if (invoice.getTaxAmount() == null) {
            invoice.setTaxAmount(BigDecimal.ZERO);
        }
        invoice.setGrossAmount(OaRecordSupport.decimal(invoice.getGrossAmount(), 18, 2, false, "发票金额"));
        invoice.setTaxAmount(OaRecordSupport.decimal(invoice.getTaxAmount(), 18, 2, false, "税额"));
        if (invoice.getTaxAmount().compareTo(invoice.getGrossAmount()) > 0) {
            throw new IllegalArgumentException("发票税额不能大于含税总额");
        }
        if (invoice.getNetAmount() == null || (invoice.getNetAmount().compareTo(BigDecimal.ZERO) == 0 && invoice.getGrossAmount().compareTo(BigDecimal.ZERO) > 0)) {
            invoice.setNetAmount(invoice.getGrossAmount().subtract(invoice.getTaxAmount()).setScale(2, RoundingMode.HALF_UP));
        } else {
            invoice.setNetAmount(OaRecordSupport.decimal(invoice.getNetAmount(), 18, 2, false, "不含税金额"));
            BigDecimal diff = invoice.getNetAmount().add(invoice.getTaxAmount()).subtract(invoice.getGrossAmount()).abs();
            if (diff.compareTo(new BigDecimal("0.02")) > 0) {
                throw new IllegalArgumentException("价税合计校验失败：不含税金额 + 税额 必须等于 含税总额（允许0.02元尾差）");
            }
        }
        if (invoice.getTaxRate() == null || (invoice.getTaxRate().compareTo(BigDecimal.ZERO) == 0 && invoice.getTaxAmount().compareTo(BigDecimal.ZERO) > 0)) {
            if (invoice.getNetAmount().compareTo(BigDecimal.ZERO) > 0 && invoice.getTaxAmount().compareTo(BigDecimal.ZERO) > 0) {
                invoice.setTaxRate(invoice.getTaxAmount().divide(invoice.getNetAmount(), 4, RoundingMode.HALF_UP));
            } else {
                invoice.setTaxRate(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
            }
        } else {
            if (invoice.getTaxRate().compareTo(BigDecimal.ZERO) < 0 || invoice.getTaxRate().compareTo(BigDecimal.ONE) > 0) {
                throw new IllegalArgumentException("税率必须在 0 到 1 之间（例如 0.13）");
            }
            invoice.setTaxRate(invoice.getTaxRate().setScale(4, RoundingMode.HALF_UP));
        }
    }

    private OaInvoice requireInvoice(Long invoiceId) {
        OaInvoice invoice = getById(invoiceId);
        if (invoice == null || !Integer.valueOf(0).equals(invoice.getDeleted())) {
            throw new IllegalArgumentException("发票不存在");
        }
        return invoice;
    }

    private record Locked(OaInvoice invoice, OaInvoiceReceiptMapper.Receivable receivable) { }

    private Locked lockInvoice(Long invoiceId) {
        OaInvoice observed = requireInvoice(invoiceId);
        OaInvoiceReceiptMapper.Receivable record = receipts.lock(observed.getReceivableId());
        OaInvoice invoice = OaRecordSupport.active(baseMapper.lockById(invoiceId, resolveTenantId()));
        if (!Objects.equals(observed.getReceivableId(), invoice.getReceivableId())) throw new IllegalArgumentException("发票绑定已改变，请刷新核对后重试");
        if (invoice.getVersion() == null || invoice.getVersion() < 0 || invoice.getVersion() == Integer.MAX_VALUE)
            throw new IllegalArgumentException("发票版本无效");
        return new Locked(invoice, record);
    }

    private void requireVersion(OaInvoice invoice, Integer expected) {
        if (expected == null || !Objects.equals(expected, invoice.getVersion())) throw new IllegalArgumentException("发票已被修改，请刷新核对后重试");
    }

    private void summarize(com.cloudflow.oa.domain.vo.InvoiceVO invoice) {
        if (invoice.getReceivableId() != null) receipts.summarize(invoice);
        else {
            BigDecimal amount = getWriteoffAmount(invoice.getInvoiceId());
            invoice.setReceivedAmount(amount); invoice.setOutstandingAmount(invoice.getGrossAmount().subtract(amount).max(BigDecimal.ZERO));
            invoice.setPendingReceivedAmount(BigDecimal.ZERO); invoice.setCurrency("CNY");
        }
    }

    private BigDecimal getWriteoffAmount(Long invoiceId) {
        return invoiceWriteoffMapper.selectByInvoiceId(invoiceId)
                .stream()
                .map(OaInvoiceWriteoff::getWriteoffAmount)
                .filter(v -> v != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void syncRelatedBusinessStatus(OaInvoice invoice) {
        if (invoice.getExpenseClaimId() != null) {
            updateExpenseInvoiceStatus(invoice.getExpenseClaimId());
        }
        if (invoice.getPaymentRequestId() != null) {
            updatePaymentInvoiceStatus(invoice.getPaymentRequestId());
        }
        if (invoice.getContractId() != null) {
            updateContractInvoiceStatus(invoice.getContractId());
        }
    }

    private void updateExpenseInvoiceStatus(Long expenseClaimId) {
        String status = aggregateInvoiceStatus(baseMapper.selectByExpenseClaimId(expenseClaimId));
        expenseClaimMapper.updateInvoiceStatus(expenseClaimId, status, resolveUserName(), LocalDateTime.now());
    }

    private void updatePaymentInvoiceStatus(Long paymentRequestId) {
        String status = aggregateInvoiceStatus(baseMapper.selectByPaymentRequestId(paymentRequestId));
        paymentRequestMapper.updateInvoiceStatus(paymentRequestId, status, resolveUserName(), LocalDateTime.now());
    }

    private void updateContractInvoiceStatus(Long contractId) {
        String status = aggregateInvoiceStatus(baseMapper.selectByContractId(contractId));
        contractMapper.updateInvoiceStatus(contractId, status, resolveUserName(), LocalDateTime.now());
    }

    private String aggregateInvoiceStatus(List<OaInvoice> invoices) {
        if (invoices.isEmpty()) {
            return "NONE";
        }
        boolean allVoid = invoices.stream().allMatch(item -> "VOID".equals(item.getStatus()));
        if (allVoid) {
            return "VOID";
        }
        boolean allFull = invoices.stream().allMatch(item -> "WRITEOFF_FULL".equals(item.getStatus()));
        if (allFull) {
            return "WRITEOFF_FULL";
        }
        boolean anyWriteoff = invoices.stream().anyMatch(item -> "WRITEOFF_FULL".equals(item.getStatus()) || "WRITEOFF_PARTIAL".equals(item.getStatus()));
        if (anyWriteoff) {
            return "WRITEOFF_PARTIAL";
        }
        return "BOUND";
    }

    private Long resolveTenantId() {
        return UserContext.getTenantId() == null ? 100000L : UserContext.getTenantId();
    }

    private String resolveUserName() {
        return StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system";
    }

    private BigDecimal defaultDecimal(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
