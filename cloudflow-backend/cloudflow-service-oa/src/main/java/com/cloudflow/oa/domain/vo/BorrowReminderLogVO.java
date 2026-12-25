package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaBorrowReminderLog;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 用印/证照逾期催还日志视图对象
 */
@Data
public class BorrowReminderLogVO {

    private Long id;
    private Long tenantId;
    private String businessType;
    private Long businessId;
    private Long resourceId;
    private String resourceName;
    private Long applicantId;
    private String applicantName;
    private String reminderType;
    private Long operatorId;
    private String operatorName;
    private String reminderContent;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reminderTime;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    public static BorrowReminderLogVO from(OaBorrowReminderLog entity) {
        if (entity == null) {
            return null;
        }
        BorrowReminderLogVO vo = new BorrowReminderLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
