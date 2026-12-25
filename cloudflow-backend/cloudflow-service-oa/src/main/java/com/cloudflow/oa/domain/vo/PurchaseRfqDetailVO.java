package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.dto.RfqSaveDTO;
import lombok.Data;

import java.util.List;

/**
 * 采购询价单详情视图对象
 */
@Data
public class PurchaseRfqDetailVO {

    private PurchaseRfqVO rfq;
    private List<PurchaseRfqItemVO> items;

    public static PurchaseRfqDetailVO from(RfqSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        PurchaseRfqDetailVO vo = new PurchaseRfqDetailVO();
        vo.setRfq(PurchaseRfqVO.from(dto.getRfq()));
        vo.setItems(dto.getItems() == null ? List.of() : dto.getItems().stream().map(PurchaseRfqItemVO::from).toList());
        return vo;
    }
}
