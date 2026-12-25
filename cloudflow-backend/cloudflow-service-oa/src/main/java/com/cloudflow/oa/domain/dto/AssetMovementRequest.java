package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaAssetMovement;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;

/**
 * 资产调拨单请求参数
 */
@Data
public class AssetMovementRequest {

    private Long movementId;
    private String movementNo;
    private Long assetId;
    private String purpose;
    private Long fromCustodianId;
    private String fromCustodianName;
    private Long toCustodianId;
    private String toCustodianName;
    private Long fromDeptId;
    private Long toDeptId;
    private String fromLocation;
    private String toLocation;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate movementDate;

    private String reason;
    private String attachmentUrl;
    private String status;
    private Integer version;

    public OaAssetMovement toEntity() {
        OaAssetMovement entity = new OaAssetMovement();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
