package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.WfReconcileAlert;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 流程业务对账告警视图。
 */
@Data
public class ReconcileAlertVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String bizModule;
    private Long bizId;
    private String wfInstanceId;
    private String bizStatus;
    private String wfStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime detectedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime resolvedAt;
    private Long resolvedBy;

    public static ReconcileAlertVO from(WfReconcileAlert entity) {
        if (entity == null) {
            return null;
        }
        ReconcileAlertVO vo = new ReconcileAlertVO();
        vo.setId(entity.getId());
        vo.setBizModule(entity.getBizModule());
        vo.setBizId(entity.getBizId());
        vo.setWfInstanceId(entity.getWfInstanceId());
        vo.setBizStatus(entity.getBizStatus());
        vo.setWfStatus(entity.getWfStatus());
        vo.setDetectedAt(entity.getDetectedAt());
        vo.setResolvedAt(entity.getResolvedAt());
        vo.setResolvedBy(entity.getResolvedBy());
        return vo;
    }
}
