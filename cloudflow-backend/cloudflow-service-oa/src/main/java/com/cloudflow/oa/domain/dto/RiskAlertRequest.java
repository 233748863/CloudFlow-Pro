package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaRiskAlert;
import lombok.Data;
import org.springframework.beans.BeanUtils;

/**
 * 风险预警查询/人工标记请求
 */
@Data
public class RiskAlertRequest {

    private Long id;
    private String businessType;
    private Long businessId;
    private String riskCode;
    private String riskName;
    private String riskLevel;
    private String riskStatus;
    private String riskSource;
    private Long ownerId;
    private String ownerName;
    private String handleRemark;

    public OaRiskAlert toEntity() {
        OaRiskAlert entity = new OaRiskAlert();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
