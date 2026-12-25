package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.dto.QuotationSaveDTO;
import lombok.Data;

import java.util.List;

/**
 * 供应商报价单详情视图对象
 */
@Data
public class SupplierQuotationDetailVO {

    private SupplierQuotationVO quotation;
    private List<SupplierQuotationItemVO> items;

    public static SupplierQuotationDetailVO from(QuotationSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        SupplierQuotationDetailVO vo = new SupplierQuotationDetailVO();
        vo.setQuotation(SupplierQuotationVO.from(dto.getQuotation()));
        vo.setItems(dto.getItems() == null ? List.of() : dto.getItems().stream().map(SupplierQuotationItemVO::from).toList());
        return vo;
    }
}
