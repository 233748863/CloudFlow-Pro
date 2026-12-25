package com.cloudflow.crm.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmPriceBook;
import com.cloudflow.crm.domain.CrmPriceBookEntry;
import com.cloudflow.crm.domain.CrmProduct;
import com.cloudflow.crm.mapper.CrmPriceBookEntryMapper;
import com.cloudflow.crm.mapper.CrmPriceBookMapper;
import com.cloudflow.crm.mapper.CrmProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 价目表明细服务（管理 crm_price_book_entry，打通产品目录 -> 价目表明细 -> 商机/报价阶梯单价与最低折扣校验）
 */
@Service
@RequiredArgsConstructor
public class CrmPriceBookEntryService {

    private final CrmPriceBookMapper priceBookMapper;
    private final CrmPriceBookEntryMapper entryMapper;
    private final CrmProductMapper productMapper;

    public List<CrmPriceBookEntry> listByPriceBook(Long priceBookId, String keyword, String status) {
        Long tenantId = CrmRecordSupport.tenantId();
        requirePriceBook(tenantId, priceBookId);
        List<CrmPriceBookEntry> list = entryMapper.selectByPriceBookId(tenantId, priceBookId, keyword, status);
        return list == null ? Collections.emptyList() : list;
    }

    public CrmPriceBookEntry findByPriceBookAndProduct(Long priceBookId, Long productId) {
        if (priceBookId == null || productId == null) {
            return null;
        }
        return entryMapper.selectByBookAndProduct(CrmRecordSupport.tenantId(), priceBookId, productId);
    }

    public Map<Long, CrmPriceBookEntry> mapActiveEntries(Long priceBookId, List<Long> productIds) {
        if (priceBookId == null || productIds == null || productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Long tenantId = CrmRecordSupport.tenantId();
        List<CrmPriceBookEntry> entries = entryMapper.selectByBookAndProductIds(tenantId, priceBookId, productIds);
        if (entries == null || entries.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, CrmPriceBookEntry> result = new LinkedHashMap<>();
        for (CrmPriceBookEntry entry : entries) {
            result.put(entry.getProductId(), entry);
        }
        return result;
    }

    @Audit(name = "维护价目表明细")
    @Transactional(rollbackFor = Exception.class)
    public CrmPriceBookEntry upsertEntry(Long priceBookId, Long productId, BigDecimal listPrice,
                                         BigDecimal minDiscountRate, String status, String remark) {
        Long tenantId = CrmRecordSupport.tenantId();
        CrmPriceBook book = requirePriceBook(tenantId, priceBookId);
        if (productId == null) {
            throw new IllegalArgumentException("产品ID不能为空");
        }
        CrmProduct product = productMapper.selectById(productId);
        if (product == null || !Objects.equals(tenantId, product.getTenantId())
                || !CrmConstants.DelFlag.NORMAL.equals(product.getDeleted())) {
            throw new IllegalArgumentException("产品不存在");
        }
        BigDecimal effectivePrice = listPrice != null ? listPrice : product.getStandardPrice();
        if (effectivePrice == null || effectivePrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("价目表标准单价不能为负数");
        }
        BigDecimal effectiveMinDiscount = minDiscountRate != null ? minDiscountRate : new BigDecimal("70.00");
        if (effectiveMinDiscount.compareTo(BigDecimal.ZERO) < 0
                || effectiveMinDiscount.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("最低折扣率须在 0 到 100 之间");
        }
        String effectiveStatus = StringUtils.hasText(status) ? status.trim().toUpperCase() : CrmConstants.PriceBookStatus.ACTIVE;
        String operator = CrmRecordSupport.userName();
        java.time.LocalDateTime now = java.time.LocalDateTime.now();

        CrmPriceBookEntry existing = entryMapper.selectByBookAndProduct(tenantId, priceBookId, productId);
        if (existing != null) {
            existing.setProductNo(product.getProductNo());
            existing.setProductName(product.getProductName());
            existing.setListPrice(effectivePrice);
            existing.setMinDiscountRate(effectiveMinDiscount);
            existing.setCurrency(StringUtils.hasText(book.getCurrency()) ? book.getCurrency() : "CNY");
            existing.setStatus(effectiveStatus);
            existing.setRemark(remark);
            existing.setUpdateBy(operator);
            existing.setUpdateTime(now);
            entryMapper.updateById(existing);
            return existing;
        }
        CrmPriceBookEntry entry = new CrmPriceBookEntry();
        entry.setTenantId(tenantId);
        entry.setPriceBookId(priceBookId);
        entry.setProductId(productId);
        entry.setProductNo(product.getProductNo());
        entry.setProductName(product.getProductName());
        entry.setListPrice(effectivePrice);
        entry.setMinDiscountRate(effectiveMinDiscount);
        entry.setCurrency(StringUtils.hasText(book.getCurrency()) ? book.getCurrency() : "CNY");
        entry.setStatus(effectiveStatus);
        entry.setRemark(remark);
        entry.setDeleted(CrmConstants.DelFlag.NORMAL);
        entry.setVersion(0);
        entry.setCreateBy(operator);
        entry.setCreateTime(now);
        entry.setUpdateBy(operator);
        entry.setUpdateTime(now);
        entryMapper.insert(entry);
        return entry;
    }

    @Audit(name = "删除价目表明细", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public boolean removeEntries(Long priceBookId, List<Long> entryIds) {
        Long tenantId = CrmRecordSupport.tenantId();
        requirePriceBook(tenantId, priceBookId);
        if (entryIds == null || entryIds.isEmpty()) {
            return false;
        }
        return entryMapper.softDeleteByIds(tenantId, entryIds, CrmRecordSupport.userName()) > 0;
    }

    private CrmPriceBook requirePriceBook(Long tenantId, Long priceBookId) {
        if (priceBookId == null) {
            throw new IllegalArgumentException("价目表ID不能为空");
        }
        CrmPriceBook book = priceBookMapper.selectById(priceBookId);
        if (book == null || !Objects.equals(tenantId, book.getTenantId())
                || !CrmConstants.DelFlag.NORMAL.equals(book.getDeleted())) {
            throw new IllegalArgumentException("价目表不存在");
        }
        return book;
    }
}
