package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.WfCallbackDeadLetter;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 回调死信记录视图。
 */
@Data
public class CallbackDeadLetterVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long tenantId;
    private String streamKey;
    private String processInstanceId;
    private String businessType;
    private Long businessId;
    private String payloadJson;
    private Integer retryCount;
    private String lastError;
    private String status;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private Integer version;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static CallbackDeadLetterVO from(WfCallbackDeadLetter entity) {
        if (entity == null) {
            return null;
        }
        CallbackDeadLetterVO vo = new CallbackDeadLetterVO();
        vo.setId(entity.getId());
        vo.setTenantId(entity.getTenantId());
        vo.setStreamKey(entity.getStreamKey());
        vo.setProcessInstanceId(entity.getProcessInstanceId());
        vo.setBusinessType(entity.getBusinessType());
        vo.setBusinessId(entity.getBusinessId());
        vo.setPayloadJson(entity.getPayloadJson());
        vo.setRetryCount(entity.getRetryCount());
        vo.setLastError(entity.getLastError());
        vo.setStatus(entity.getStatus());
        vo.setCreateTime(entity.getCreateTime());
        vo.setVersion(entity.getVersion());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }
}
