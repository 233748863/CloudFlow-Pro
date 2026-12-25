package com.cloudflow.oa.domain.dto;

import lombok.Data;

import java.util.List;

/**
 * 供应商报价单保存请求
 */
@Data
public class QuotationSaveRequest {

    private SupplierQuotationInput quotation;
    private List<SupplierQuotationItemInput> items;

    public QuotationSaveDTO toDTO() {
        QuotationSaveDTO dto = new QuotationSaveDTO();
        dto.setQuotation(quotation == null ? null : quotation.toEntity());
        dto.setItems(items == null ? List.of() : items.stream().map(SupplierQuotationItemInput::toEntity).toList());
        return dto;
    }
}
