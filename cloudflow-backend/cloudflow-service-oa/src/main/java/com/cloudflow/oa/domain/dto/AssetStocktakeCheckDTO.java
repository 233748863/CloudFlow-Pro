package com.cloudflow.oa.domain.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 固定资产盘点结果确认请求参数（支持单条扫码确认与批量确认）。
 */
@Data
public class AssetStocktakeCheckDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 单条确认：盘点明细ID */
    private Long itemId;

    /** 单条确认：资产ID */
    private Long assetId;

    /** 单条确认：资产编码（扫码确认） */
    private String assetCode;

    /** 单条确认：盘点结果(MATCHED/SURPLUS/SHORTAGE/DAMAGED) */
    private String checkResult;

    /** 单条确认：实盘存放地点 */
    private String actualLocation;

    /** 单条确认：实盘保管人ID */
    private Long actualCustodianId;

    /** 单条确认：盘点说明 */
    private String remark;

    public void setResultStatus(String resultStatus) {
        if (this.checkResult == null || this.checkResult.isBlank()) {
            this.checkResult = resultStatus;
        }
    }

    /** 批量确认列表 */
    private List<CheckItem> items;

    @Data
    public static class CheckItem implements Serializable {

        private static final long serialVersionUID = 1L;

        private Long itemId;
        private Long assetId;
        private String assetCode;
        private String checkResult;
        private String actualLocation;
        private Long actualCustodianId;
        private String remark;
    }
}
