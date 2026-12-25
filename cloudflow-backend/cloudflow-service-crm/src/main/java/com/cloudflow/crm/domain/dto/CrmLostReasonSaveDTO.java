package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmLostReasonSaveDTO {
    private Long reasonId;
    private String reasonCode;
    private String reasonName;
    private String reasonCategory;
    private Integer sortNo;
    private String status;
    private String remark;
    private Integer version;
}
