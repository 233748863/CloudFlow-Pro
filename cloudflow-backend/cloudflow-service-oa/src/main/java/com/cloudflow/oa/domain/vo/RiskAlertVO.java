package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaRiskAlert;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * OA 风险预警视图对象
 */
@Data
public class RiskAlertVO {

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

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime detectedTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime handledTime;

    private Long handlerId;
    private String handlerName;
    private String handleRemark;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static RiskAlertVO from(OaRiskAlert entity) {
        if (entity == null) {
            return null;
        }
        RiskAlertVO vo = new RiskAlertVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
