package com.cloudflow.oa.controller.inner;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.message.api.MessageAttachment;
import com.cloudflow.common.message.api.MessageSourceCheck;
import com.cloudflow.common.message.api.MessageSourceResult;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.oa.domain.SysAnnouncement;
import com.cloudflow.oa.service.ISysAnnouncementService;
import com.cloudflow.oa.service.impl.OaMeetingReminderService;
import com.cloudflow.oa.service.impl.OaRfqMessageSourceService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * OA 内部公告与消息来源核验接口
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/inner/oa")
public class InnerAnnouncementMessageController {

    private static final String CRM_CALLERS =
            "${cloudflow.security.inner.oa.announcement-callers:cloudflow-service-crm}";

    private final ISysAnnouncementService sysAnnouncementService;
    private final OaRfqMessageSourceService rfqSources;
    private final OaMeetingReminderService meetingReminders;

    @Data
    public static class InnerAnnouncementPublishRequest {
        private String title;
        private String content;
        private String type;
        private String priority;
        private String scopeType;
        private String scopeValue;
        private Long tenantId;
        private Long senderId;
        private String createBy;
        private LocalDateTime expireTime;
    }

    @Inner(allowedServices = {CRM_CALLERS})
    @RepeatSubmit
    @PostMapping("/announcement/publish")
    public R<Long> publish(@RequestBody InnerAnnouncementPublishRequest request) {
        if (request == null || !StringUtils.hasText(request.getTitle())) {
            return R.fail("公告标题不能为空");
        }
        if (!StringUtils.hasText(request.getContent())) {
            return R.fail("公告内容不能为空");
        }
        SysAnnouncement announcement = new SysAnnouncement();
        announcement.setTitle(request.getTitle());
        announcement.setContent(request.getContent());
        announcement.setType(StringUtils.hasText(request.getType()) ? request.getType() : "1");
        announcement.setPriority(StringUtils.hasText(request.getPriority()) ? request.getPriority() : "M");
        announcement.setScopeType(StringUtils.hasText(request.getScopeType()) ? request.getScopeType() : "ALL");
        announcement.setScopeValue(request.getScopeValue());
        announcement.setTenantId(request.getTenantId());
        announcement.setSenderId(request.getSenderId());
        announcement.setCreateBy(StringUtils.hasText(request.getCreateBy()) ? request.getCreateBy() : "system");
        announcement.setIsTop(0);
        announcement.setExpireTime(request.getExpireTime() == null
                ? LocalDateTime.now().plusDays(7)
                : request.getExpireTime());
        boolean ok = sysAnnouncementService.publish(announcement);
        return ok ? R.ok(announcement.getAnnouncementId()) : R.fail("发布公告失败");
    }

    @PostMapping("/message/verify")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "核实内部邮件业务来源", logParams = false)
    public R<MessageSourceResult> verify(@RequestBody MessageSourceCheck request) {
        boolean isMeeting = request != null && request.request() != null
                && OaMeetingReminderService.BUSINESS_TYPE.equals(request.request().getBizType());
        return R.ok(isMeeting ? meetingReminders.verify(request) : rfqSources.verify(request));
    }

    @PostMapping("/message/attachments")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "读取内部邮件私有附件", logParams = false)
    public R<List<MessageAttachment>> attachments(@RequestBody MessageSourceCheck request) {
        return R.ok(rfqSources.attachments(request));
    }
}
