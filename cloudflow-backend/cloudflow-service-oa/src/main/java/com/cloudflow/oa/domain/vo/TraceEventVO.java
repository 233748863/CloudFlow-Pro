package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaTraceEvent;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class TraceEventVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long tenantId;
    private String businessType;
    private Long businessId;
    private String relatedType;
    private Long relatedId;
    private String eventType;
    private String eventTitle;
    private String eventContent;
    private Long operatorId;
    private String operatorName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime eventTime;
    private String snapshotJson;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    public static TraceEventVO from(OaTraceEvent entity) {
        if (entity == null) {
            return null;
        }
        TraceEventVO vo = new TraceEventVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
