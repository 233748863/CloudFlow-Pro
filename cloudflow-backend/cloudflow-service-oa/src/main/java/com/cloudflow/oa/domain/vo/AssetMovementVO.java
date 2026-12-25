package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaAssetMovement;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 资产调拨单视图对象
 */
@Data
public class AssetMovementVO {

    private Long movementId;
    private Long tenantId;
    private String movementNo;
    private Long assetId;
    private String assetName;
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
    private String instanceId;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public String getMovementType() {
        return purpose;
    }

    public String getApplicantName() {
        return fromCustodianName != null && !fromCustodianName.isBlank() ? fromCustodianName : createBy;
    }

    public String getTargetUserName() {
        return toCustodianName;
    }

    public static AssetMovementVO from(OaAssetMovement entity) {
        if (entity == null) {
            return null;
        }
        AssetMovementVO vo = new AssetMovementVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
