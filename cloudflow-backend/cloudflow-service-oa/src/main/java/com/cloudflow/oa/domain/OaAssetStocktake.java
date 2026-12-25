package com.cloudflow.oa.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * OA 固定资产盘点单实体。
 */
@Data
@TableName("oa_asset_stocktake")
public class OaAssetStocktake implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long stocktakeId;

    private Long tenantId;

    private String stocktakeNo;

    private String title;

    private Long scopeDeptId;

    private Long scopeCategoryId;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planDate;

    /** 状态(DRAFT/IN_PROGRESS/COMPLETED/CANCELLED) */
    private String status;

    private Integer totalCount;

    private Integer matchedCount;

    private Integer surplusCount;

    private Integer shortageCount;

    private Long ownerId;

    private String ownerName;

    private String remark;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime completedTime;

    @TableField(fill = FieldFill.INSERT)
    private Integer deleted;

    @Version
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
