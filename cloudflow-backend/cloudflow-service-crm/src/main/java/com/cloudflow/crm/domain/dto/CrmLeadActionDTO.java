package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmLeadActionDTO {
    private String action;
    private Integer version;
    private String comment;
    private String reason;
    private String disqualifyReason;
    private Integer unsubscribeFlag;
}
