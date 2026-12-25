package com.cloudflow.crm.domain.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class CrmMassEmailPolicyVO {
    private Boolean sendingEnabled;
    private Boolean trackingEnabled;
    private String publicOrigin;
    private List<String> allowedHosts = new ArrayList<>();
    private Integer confirmationThreshold;
    private String reason;
}
