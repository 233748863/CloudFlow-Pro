package com.cloudflow.oa.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 固定资产盘点单列表视图对象。
 */
@Data
public class AssetStocktakeVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long stocktakeId;
    private String stocktakeNo;
    private String title;
    private Long scopeDeptId;
    private Long scopeCategoryId;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planDate;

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

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public Integer getLossCount() {
        return shortageCount;
    }
}
