package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class HrMallItemPayload {

    private Long id;

    private Long tenantId;
    private String itemNo;
    private String itemName;
    private String category;
    private Integer pointPrice;
    private Integer stock;
    private Integer sortOrder;
    private Integer salesCount;
    private String coverImage;

    private List<String> images;

    private String detailHtml;
    private String status;
    private Integer approvalThreshold;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
