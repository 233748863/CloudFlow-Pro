package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaProjectRisk;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class ProjectRiskRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long riskId;
    private Long tenantId;
    private Long projectId;
    private String riskCode;
    private String riskName;
    private String riskLevel;
    private String status;
    private Long ownerId;
    private String ownerName;
    private String triggerSource;
    private String summary;
    private String actionPlan;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime resolvedTime;
    private Integer version;

    public OaProjectRisk toEntity() {
        OaProjectRisk entity = new OaProjectRisk();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
