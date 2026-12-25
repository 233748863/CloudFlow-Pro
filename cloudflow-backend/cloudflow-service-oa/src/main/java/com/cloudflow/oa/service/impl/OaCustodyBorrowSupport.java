package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.message.api.MessageSender;
import com.cloudflow.oa.domain.OaBorrowReminderLog;
import com.cloudflow.oa.mapper.OaBorrowReminderLogMapper;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.util.OaBorrowConstants;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 印章与证照借用、归还、续期共享支撑工具。
 */
public final class OaCustodyBorrowSupport {

    private static final DateTimeFormatter DATE_COMPACT_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final List<String> ACTIVE_RESERVATION_STATUSES = List.of(
            OaBorrowConstants.STATUS_APPROVING,
            "PENDING",
            OaBorrowConstants.STATUS_APPROVED,
            OaBorrowConstants.STATUS_BORROWED,
            OaBorrowConstants.STATUS_OVERDUE
    );
    public static final List<String> APPROVING_STATUSES = List.of(
            OaBorrowConstants.STATUS_APPROVING,
            "PENDING"
    );

    private OaCustodyBorrowSupport() {
    }

    public static Long resolveTenantId() {
        return UserContext.getTenantId() == null ? OaBorrowConstants.DEFAULT_TENANT_ID : UserContext.getTenantId();
    }

    public static String resolveOperatorName() {
        return StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system";
    }

    public static LocalDateTime resolveBorrowTime(LocalDateTime expectedBorrowTime) {
        return expectedBorrowTime == null ? LocalDateTime.now() : expectedBorrowTime;
    }

    public static String generateDailySeqNo(String prefix, Integer maxSeq) {
        String today = LocalDate.now().format(DATE_COMPACT_FORMATTER);
        int nextSeq = (maxSeq == null ? 0 : maxSeq) + 1;
        return String.format("%s%s%04d", prefix, today, nextSeq);
    }

    public static String formatDateTime(LocalDateTime value) {
        return value == null ? null : DATE_TIME_FORMATTER.format(value);
    }

    public static String formatDate(LocalDate value) {
        return value == null ? null : DateTimeFormatter.ISO_LOCAL_DATE.format(value);
    }

    public static boolean isApprovingStatus(String status) {
        return OaBorrowConstants.STATUS_APPROVING.equals(status) || "PENDING".equals(status);
    }

    public static void assertDraftStatus(String status, String actionLabel) {
        if (!OaBorrowConstants.STATUS_DRAFT.equals(status)) {
            throw new IllegalArgumentException("只有草稿状态可以" + actionLabel);
        }
    }

    public static void assertDeletableStatus(String status, String entityLabel) {
        if (!OaBorrowConstants.STATUS_DRAFT.equals(status)
                && !OaBorrowConstants.STATUS_CANCELLED.equals(status)
                && !OaBorrowConstants.STATUS_REJECTED.equals(status)) {
            throw new IllegalArgumentException("只有草稿、已取消或已驳回的" + entityLabel + "可以删除");
        }
    }

    public static void assertCancellableStatus(String status, String entityLabel) {
        if (!OaBorrowConstants.STATUS_DRAFT.equals(status) && !isApprovingStatus(status)) {
            throw new IllegalArgumentException("只有草稿或审批中的" + entityLabel + "可以取消");
        }
    }

    public static void assertApprovedForBorrow(String status, String entityLabel) {
        if (!OaBorrowConstants.STATUS_APPROVED.equals(status)) {
            throw new IllegalArgumentException("只有审批通过的" + entityLabel + "可以借出");
        }
    }

    public static void assertBorrowedOrOverdue(String status, String entityLabel, String actionLabel) {
        if (!OaBorrowConstants.STATUS_BORROWED.equals(status)
                && !OaBorrowConstants.STATUS_OVERDUE.equals(status)) {
            throw new IllegalArgumentException("只有已借出或逾期的" + entityLabel + "可以" + actionLabel);
        }
    }

    public static void assertResourceAvailable(Integer deleted,
                                               String status,
                                               String resourceLabel,
                                               boolean strictAvailable) {
        if (!Integer.valueOf(0).equals(deleted)) {
            throw new IllegalArgumentException(resourceLabel + "不存在");
        }
        if (OaBorrowConstants.RESOURCE_DISABLED.equals(status)) {
            throw new IllegalArgumentException(resourceLabel + "已停用");
        }
        if (strictAvailable && !OaBorrowConstants.RESOURCE_AVAILABLE.equals(status)) {
            throw new IllegalArgumentException(resourceLabel + "当前不可借出");
        }
    }

    public static void assertResourceRenewable(Integer deleted, String status, String resourceLabel) {
        if (!Integer.valueOf(0).equals(deleted)) {
            throw new IllegalArgumentException(resourceLabel + "不存在");
        }
        if (OaBorrowConstants.RESOURCE_DISABLED.equals(status)) {
            throw new IllegalArgumentException("停用" + resourceLabel + "不能续期");
        }
    }

    public static void validateRenewalDatesAndReason(LocalDate newIssueDate,
                                                     LocalDate newExpireDate,
                                                     String renewalReason) {
        if (newExpireDate == null) {
            throw new IllegalArgumentException("新到期日期不能为空");
        }
        if (newIssueDate != null && newIssueDate.isAfter(newExpireDate)) {
            throw new IllegalArgumentException("新签发日期不能晚于新到期日期");
        }
        if (!StringUtils.hasText(renewalReason)) {
            throw new IllegalArgumentException("续期原因不能为空");
        }
    }

    public static boolean hasAutoReminder(OaBorrowReminderLogMapper reminderLogMapper,
                                          String businessType,
                                          Long businessId) {
        Long existing = reminderLogMapper.selectCount(new LambdaQueryWrapper<OaBorrowReminderLog>()
                .eq(OaBorrowReminderLog::getBusinessType, businessType)
                .eq(OaBorrowReminderLog::getBusinessId, businessId)
                .eq(OaBorrowReminderLog::getReminderType, OaBorrowConstants.REMINDER_AUTO));
        return existing != null && existing > 0L;
    }

    public static void recordReminderAndNotify(OaBorrowReminderLogMapper reminderLogMapper,
                                               MessageSender messageSender,
                                               Long tenantId,
                                               String businessType,
                                               Long businessId,
                                               Long resourceId,
                                               String resourceName,
                                               Long applicantId,
                                               String applicantName,
                                               Long keeperId,
                                               String reminderType,
                                               String content,
                                               String applicantNoticeTitle,
                                               String keeperNoticeTitle) {
        LocalDateTime now = LocalDateTime.now();
        String operatorName = resolveOperatorName();
        OaBorrowReminderLog reminderLog = new OaBorrowReminderLog();
        reminderLog.setTenantId(tenantId);
        reminderLog.setBusinessType(businessType);
        reminderLog.setBusinessId(businessId);
        reminderLog.setResourceId(resourceId);
        reminderLog.setResourceName(resourceName);
        reminderLog.setApplicantId(applicantId);
        reminderLog.setApplicantName(applicantName);
        reminderLog.setReminderType(reminderType);
        reminderLog.setOperatorId(UserContext.getUserId());
        reminderLog.setOperatorName(operatorName);
        reminderLog.setReminderContent(content);
        reminderLog.setReminderTime(now);
        reminderLog.setCreateBy(operatorName);
        reminderLog.setCreateTime(now);
        reminderLogMapper.insert(reminderLog);

        messageSender.send(applicantId, applicantNoticeTitle, content, "2",
                reminderLog.getOperatorId(), operatorName);
        if (keeperId != null && !keeperId.equals(applicantId)) {
            messageSender.send(keeperId, keeperNoticeTitle, content, "2",
                    reminderLog.getOperatorId(), operatorName);
        }
    }

    public static void cancelWorkflowIfNeeded(OaWorkflowBridgeService oaWorkflowBridgeService,
                                              String businessType,
                                              Long businessId,
                                              String previousStatus,
                                              String instanceId,
                                              String reason) {
        if (isApprovingStatus(previousStatus) || StringUtils.hasText(instanceId)) {
            oaWorkflowBridgeService.cancelWorkflow(businessType, businessId, instanceId, reason);
        }
    }
}
