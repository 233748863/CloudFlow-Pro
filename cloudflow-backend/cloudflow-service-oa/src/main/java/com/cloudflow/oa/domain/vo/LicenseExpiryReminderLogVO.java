package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaLicenseExpiryReminderLog;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 证照到期提醒日志视图对象
 */
@Data
public class LicenseExpiryReminderLogVO {

    private Long id;
    private Long tenantId;
    private Long licenseId;
    private String licenseName;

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

    public static LicenseExpiryReminderLogVO from(OaLicenseExpiryReminderLog entity) {
        if (entity == null) {
            return null;
        }
        LicenseExpiryReminderLogVO vo = new LicenseExpiryReminderLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
