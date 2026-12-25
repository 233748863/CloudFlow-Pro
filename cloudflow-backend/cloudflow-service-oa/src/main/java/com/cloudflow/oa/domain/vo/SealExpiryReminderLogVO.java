package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaSealExpiryReminderLog;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 印章到期提醒日志视图对象
 */
@Data
public class SealExpiryReminderLogVO {

    private Long id;
    private Long tenantId;
    private Long sealId;
    private String sealName;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expireDate;

    private Integer daysBefore;
    private Long recipientId;
    private String recipientName;
    private String reminderType;
    private Long operatorId;
    private String operatorName;
    private String reminderContent;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reminderTime;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    public static SealExpiryReminderLogVO from(OaSealExpiryReminderLog entity) {
        if (entity == null) {
            return null;
        }
        SealExpiryReminderLogVO vo = new SealExpiryReminderLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
