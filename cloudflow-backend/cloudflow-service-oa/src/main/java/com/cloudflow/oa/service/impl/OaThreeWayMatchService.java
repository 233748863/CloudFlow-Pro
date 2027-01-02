package com.cloudflow.oa.service.impl;

import com.cloudflow.oa.domain.BizPurchaseItem;
import com.cloudflow.oa.domain.BizPurchaseRequest;
import com.cloudflow.oa.domain.OaInvoice;
import com.cloudflow.oa.domain.dto.BusinessRuleDTO;
import com.cloudflow.oa.domain.vo.ThreeWayMatchVO;
import com.cloudflow.oa.mapper.BizPurchaseItemMapper;
import com.cloudflow.oa.mapper.BizPurchaseRequestMapper;
import com.cloudflow.oa.mapper.OaInvoiceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 采购订单(PO)-收货单(GRN)-进项发票(Invoice)三单容差匹配服务。
 */
@Service
@RequiredArgsConstructor
public class OaThreeWayMatchService {

    public static final String RULE_TOLERANCE = "oa.purchase.threeway.tolerance";
    public static final String RULE_ENFORCE = "oa.purchase.threeway.enforce";
    public static final BigDecimal DEFAULT_TOLERANCE_RATIO = new BigDecimal("0.0200");

    private final BizPurchaseRequestMapper purchaseRequestMapper;
    private final BizPurchaseItemMapper purchaseItemMapper;
    private final OaInvoiceMapper invoiceMapper;
    private final OaBusinessRuleService businessRuleService;

    public ThreeWayMatchVO evaluate(Long purchaseId) {
        BizPurchaseRequest purchase = OaRecordSupport.active(purchaseRequestMapper.selectById(purchaseId));
        List<BizPurchaseItem> items = purchaseItemMapper.selectByPurchaseId(purchase.getId(), purchase.getTenantId());
        List<OaInvoice> invoices = collectLinkedInvoices(purchase);
        ThreeWayMatchVO result = evaluate(purchase, items, invoices);
        persistMatchStatus(purchase, result.getMatchStatus());
        return result;
    }

    public ThreeWayMatchVO evaluate(BizPurchaseRequest purchase, List<BizPurchaseItem> items, List<OaInvoice> invoices) {
        BigDecimal tolerance = resolveToleranceRatio();
        boolean enforce = resolveEnforceBlocking();
        return evaluate(purchase, items, invoices, tolerance, enforce);
    }

    public ThreeWayMatchVO evaluate(BizPurchaseRequest purchase,
                                    List<BizPurchaseItem> items,
                                    List<OaInvoice> invoices,
                                    BigDecimal toleranceRatio,
                                    boolean enforceBlocking) {
        ThreeWayMatchVO vo = new ThreeWayMatchVO();
        vo.setPurchaseId(purchase.getId());
        vo.setPurchaseNo(purchase.getPurchaseNo());
        vo.setCurrency(StringUtils.hasText(purchase.getCurrency()) ? purchase.getCurrency() : "CNY");
        BigDecimal tolerance = toleranceRatio == null || toleranceRatio.compareTo(BigDecimal.ZERO) < 0
                ? DEFAULT_TOLERANCE_RATIO : toleranceRatio;
        vo.setToleranceRatio(tolerance);
        vo.setEnforceBlocking(enforceBlocking);

        BigDecimal poAmount = BigDecimal.ZERO;
        BigDecimal receivedAmount = BigDecimal.ZERO;
        int poQty = 0;
        int receivedQty = 0;
        boolean hasTangibleItem = false;

        List<BizPurchaseItem> safeItems = items == null ? List.of() : items;
        for (BizPurchaseItem item : safeItems) {
            if (item == null) {
                continue;
            }
            int qty = item.getQuantity() == null ? 0 : Math.max(0, item.getQuantity());
            int recQty = item.getReceivedQuantity() == null ? 0 : Math.max(0, item.getReceivedQuantity());
            BigDecimal lineAmount = item.getAmount() != null ? item.getAmount()
                    : (item.getUnitPrice() == null ? BigDecimal.ZERO : item.getUnitPrice().multiply(BigDecimal.valueOf(qty)));
            poQty += qty;
            receivedQty += recQty;
            poAmount = poAmount.add(lineAmount);
            if (qty > 0 && recQty > 0) {
                BigDecimal lineReceived = lineAmount.multiply(BigDecimal.valueOf(recQty))
                        .divide(BigDecimal.valueOf(qty), 2, RoundingMode.HALF_UP);
                receivedAmount = receivedAmount.add(lineReceived);
            }
            String itemType = StringUtils.hasText(item.getItemType()) ? item.getItemType().toUpperCase() : "CONSUMABLE";
            if (!"SERVICE".equals(itemType)) {
                hasTangibleItem = true;
            }
        }
        if (poAmount.compareTo(BigDecimal.ZERO) == 0 && purchase.getTotalAmount() != null) {
            poAmount = purchase.getTotalAmount();
        }
        poAmount = poAmount.setScale(2, RoundingMode.HALF_UP);
        receivedAmount = receivedAmount.setScale(2, RoundingMode.HALF_UP);

        List<OaInvoice> validInvoices = new ArrayList<>();
        BigDecimal invoicedAmount = BigDecimal.ZERO;
        int verifiedCount = 0;
        if (invoices != null) {
            for (OaInvoice inv : invoices) {
                if (inv == null || Integer.valueOf(1).equals(inv.getDeleted()) || "VOID".equalsIgnoreCase(inv.getStatus())) {
                    continue;
                }
                if (StringUtils.hasText(inv.getInvoiceDirection()) && !"INPUT".equalsIgnoreCase(inv.getInvoiceDirection())) {
                    continue;
                }
                validInvoices.add(inv);
                if (inv.getGrossAmount() != null) {
                    invoicedAmount = invoicedAmount.add(inv.getGrossAmount());
                }
                if (Integer.valueOf(1).equals(inv.getVerifiedFlag())) {
                    verifiedCount++;
                }
            }
        }
        invoicedAmount = invoicedAmount.setScale(2, RoundingMode.HALF_UP);

        vo.setPoTotalAmount(poAmount);
        vo.setReceivedAmount(receivedAmount);
        vo.setInvoicedAmount(invoicedAmount);
        vo.setPoTotalQuantity(poQty);
        vo.setReceivedQuantity(receivedQty);
        vo.setInvoicedCount(validInvoices.size());
        vo.setVerifiedInvoiceCount(verifiedCount);

        BigDecimal qtyVariance = poQty <= 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(poQty - receivedQty).abs()
                .divide(BigDecimal.valueOf(poQty), 4, RoundingMode.HALF_UP);
        vo.setQtyVarianceRatio(qtyVariance);

        BigDecimal invoiceVsReceivedDiff = invoicedAmount.subtract(receivedAmount).setScale(2, RoundingMode.HALF_UP);
        BigDecimal invoiceVsPoDiff = invoicedAmount.subtract(poAmount).setScale(2, RoundingMode.HALF_UP);
        vo.setInvoiceVsReceivedDiff(invoiceVsReceivedDiff);
        vo.setInvoiceVsPoDiff(invoiceVsPoDiff);

        BigDecimal denominator = receivedAmount.compareTo(BigDecimal.ZERO) > 0 ? receivedAmount : poAmount;
        BigDecimal amountVariance = denominator.compareTo(BigDecimal.ZERO) <= 0 ? BigDecimal.ZERO
                : invoicedAmount.subtract(denominator).abs().divide(denominator, 4, RoundingMode.HALF_UP);
        vo.setAmountVarianceRatio(amountVariance);

        List<String> warnings = new ArrayList<>();
        List<String> blockers = new ArrayList<>();

        BigDecimal allowedOverPo = poAmount.multiply(BigDecimal.ONE.add(tolerance)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal allowedOverReceived = receivedAmount.multiply(BigDecimal.ONE.add(tolerance)).setScale(2, RoundingMode.HALF_UP);

        boolean overPo = invoicedAmount.compareTo(BigDecimal.ZERO) > 0
                && poAmount.compareTo(BigDecimal.ZERO) > 0
                && invoicedAmount.compareTo(allowedOverPo) > 0;
        boolean overReceived = invoicedAmount.compareTo(BigDecimal.ZERO) > 0
                && receivedAmount.compareTo(BigDecimal.ZERO) > 0
                && invoicedAmount.compareTo(allowedOverReceived) > 0;

        if (overPo) {
            String msg = "进项发票总额(" + invoicedAmount + ")超出采购订单金额(" + poAmount + ")容差上限(" + allowedOverPo + ")";
            warnings.add(msg);
            blockers.add(msg);
        }
        if (overReceived) {
            String msg = "进项发票总额(" + invoicedAmount + ")超出已收货金额(" + receivedAmount + ")容差上限(" + allowedOverReceived + ")";
            warnings.add(msg);
            blockers.add(msg);
        }
        if (receivedQty == 0 && hasTangibleItem) {
            String msg = "实物采购尚未完成到货收货(GRN=0)";
            warnings.add(msg);
            if (enforceBlocking) {
                blockers.add(msg);
            }
        } else if (receivedQty < poQty) {
            warnings.add("采购订单尚未全量收货（已收 " + receivedQty + "/" + poQty + "）");
        }
        if (validInvoices.isEmpty()) {
            String msg = "尚未关联有效进项发票";
            warnings.add(msg);
            if (enforceBlocking) {
                blockers.add(msg);
            }
        } else if (verifiedCount < validInvoices.size()) {
            warnings.add("尚有 " + (validInvoices.size() - verifiedCount) + " 张进项发票未完成验真");
        }

        String status;
        if (overPo || overReceived) {
            status = "VARIANCE_BLOCKED";
        } else if (receivedQty == 0 && hasTangibleItem) {
            status = "MISSING_RECEIPT";
        } else if (validInvoices.isEmpty()) {
            status = "MISSING_INVOICE";
        } else if (receivedQty == poQty && invoiceVsPoDiff.abs().compareTo(poAmount.multiply(tolerance).setScale(2, RoundingMode.HALF_UP)) <= 0) {
            status = "MATCHED";
        } else {
            status = "PARTIAL";
        }

        vo.setMatchStatus(status);
        vo.setWarnings(warnings);
        vo.setBlockingReasons(blockers);
        return vo;
    }

    public List<OaInvoice> collectLinkedInvoices(BizPurchaseRequest purchase) {
        if (purchase == null || invoiceMapper == null) {
            return List.of();
        }
        Map<Long, OaInvoice> merged = new LinkedHashMap<>();
        if (purchase.getId() != null) {
            List<OaInvoice> byPurchase = invoiceMapper.selectByPurchaseId(purchase.getId());
            if (byPurchase != null) {
                for (OaInvoice inv : byPurchase) {
                    if (inv != null && inv.getInvoiceId() != null) {
                        merged.put(inv.getInvoiceId(), inv);
                    }
                }
            }
        }
        if (purchase.getPaymentRequestId() != null) {
            List<OaInvoice> byPayment = invoiceMapper.selectByPaymentRequestId(purchase.getPaymentRequestId());
            if (byPayment != null) {
                for (OaInvoice inv : byPayment) {
                    if (inv != null && inv.getInvoiceId() != null) {
                        merged.put(inv.getInvoiceId(), inv);
                    }
                }
            }
        }
        return new ArrayList<>(merged.values());
    }

    private void persistMatchStatus(BizPurchaseRequest purchase, String status) {
        if (purchase == null || purchase.getId() == null || !StringUtils.hasText(status)) {
            return;
        }
        if (status.equals(purchase.getThreeWayMatchStatus())) {
            return;
        }
        purchaseRequestMapper.updateThreeWayMatchStatus(
                purchase.getId(), status, OaRecordSupport.userName(), LocalDateTime.now());
    }

    private BigDecimal resolveToleranceRatio() {
        if (businessRuleService == null) {
            return DEFAULT_TOLERANCE_RATIO;
        }
        BusinessRuleDTO rule = businessRuleService.findEffectiveOptional(RULE_TOLERANCE);
        if (rule == null || Integer.valueOf(0).equals(rule.getEnabled()) || rule.getThresholdValue() == null) {
            return DEFAULT_TOLERANCE_RATIO;
        }
        BigDecimal value = rule.getThresholdValue();
        if (value.compareTo(BigDecimal.ONE) > 0) {
            return value.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
        }
        return value.max(BigDecimal.ZERO);
    }

    private boolean resolveEnforceBlocking() {
        if (businessRuleService == null) {
            return false;
        }
        BusinessRuleDTO rule = businessRuleService.findEffectiveOptional(RULE_ENFORCE);
        if (rule == null || Integer.valueOf(0).equals(rule.getEnabled())) {
            return false;
        }
        return "BLOCK".equalsIgnoreCase(rule.getEffect());
    }
}
