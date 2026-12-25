package com.cloudflow.oa.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 固定资产盘点明细视图对象。
 */
@Data
public class AssetStocktakeItemVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long itemId;
    private Long stocktakeId;
    private Long assetId;
    private String assetCode;
    private String assetName;
    private String expectedLocation;
    private String actualLocation;
    private Long expectedCustodianId;
    private Long actualCustodianId;
    private String checkResult;
    private String checkedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime checkedTime;

    private Long movementId;
    private String remark;

    public String getResultStatus() {
        return checkResult;
    }
}
