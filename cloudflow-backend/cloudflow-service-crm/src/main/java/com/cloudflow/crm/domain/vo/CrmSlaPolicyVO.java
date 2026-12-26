package com.cloudflow.crm.domain.vo;

import com.cloudflow.crm.domain.CrmSlaPolicy;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class CrmSlaPolicyVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long policyId;
    private Long tenantId;
    private String policyCode;
    private String policyName;
    private String entityType;
    private String entityId;
    private Long holidayCalendarId;
    private Integer applyForResolution;
    private Integer roundTheClockFlag;
    private Integer defaultFlag;
    private Integer priority;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveStart;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveEnd;
    private String status;
    private String remark;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
    private String severity;
    private Integer firstResponseMinutes;
    private Integer resolutionMinutes;
    private Integer enabledFlag;
    private List<CrmSlaPriorityVO> priorities;

    public static CrmSlaPolicyVO from(CrmSlaPolicy entity) {
        if (entity == null) {
            return null;
        }
        CrmSlaPolicyVO vo = new CrmSlaPolicyVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setEnabledFlag("ENABLED".equalsIgnoreCase(entity.getStatus()) ? 1 : 0);
        return vo;
    }
}
