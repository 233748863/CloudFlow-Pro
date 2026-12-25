package com.cloudflow.oa.domain.dto;

import lombok.Data;

import java.util.List;

/**
 * 采购询价单保存请求
 */
@Data
public class RfqSaveRequest {

    private PurchaseRfqInput rfq;
    private List<PurchaseRfqItemInput> items;

    public RfqSaveDTO toDTO() {
        RfqSaveDTO dto = new RfqSaveDTO();
        dto.setRfq(rfq == null ? null : rfq.toEntity());
        dto.setItems(items == null ? List.of() : items.stream().map(PurchaseRfqItemInput::toEntity).toList());
        return dto;
    }
}
