package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

public final class InnerAuthReferenceModels {

    private InnerAuthReferenceModels() {
    }

    @Data
    public static class UserOptionVO {
        private Long userId;
        private String userName;
        private String nickName;
        private Long deptId;
        private String deptName;
        private String email;
        private String phonenumber;
        private String avatar;
        private String status;
        private Integer deleted;
    }

    @Data
    public static class DeptDetailVO {
        private Long deptId;
        private Long parentId;
        private String deptName;
        private String ancestors;
        private Integer orderNum;
        private Long leaderUserId;
        private Long activeLeaderUserId;
        private String leaderName;
        private String phone;
        private String email;
        private Long holidayCalendarId;
        private String status;
        private Integer deleted;
    }

    @Data
    public static class HolidayCalendarFactVO {
        private Long calendarId;
        private Integer calendarVersion;
        private String status;
        private String weeklyRestDays;
        private Integer defaultFlag;
        private Long dateId;
        private Integer dateVersion;
        private String dateType;
        private String holidayName;
        private Integer triplePayFlag;
        private Integer yearNo;
    }

    @Data
    public static class HolidayCalendarSummaryVO {
        private Long calendarId;
        private String calendarName;
        private String status;
        private Integer defaultFlag;
        private String weeklyRestDays;
        private Integer version;
    }

    @Data
    public static class MessageRecordVO {
        private Long recordId;
        private Long tenantId;
        private Long receiverId;
        private String channelType;
        private String title;
        private String content;
        private String messageCategory;
        private String bizType;
        private String bizId;
        private String linkUrl;
        private String sendStatus;
        private Integer readFlag;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime sendTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updateTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime readTime;
    }

    @Data
    public static class DailyCountVO {
        private String statDate;
        private Long countValue;
    }

    @Data
    public static class RuleVersionVO {
        private Long revisionId;
        private Long ruleId;
        private String ruleCode;
        private Integer versionNo;
        private java.math.BigDecimal thresholdValue;
        private String effect;
        private Integer enabled;
        private Integer priority;
        private String snapshotJson;
        private String status;
    }

    @Data
    public static class PortalIdentityVO {
        private Long portalUserId;
        private Long tenantId;
        private Long customerId;
        private Long contactId;
        private String userType;
        private String refBizType;
        private Long sessionVersion;
        private String loginAccount;
        private String status;
        private String tenantStatus;
        private LocalDateTime tenantExpireTime;
    }

    @Data
    public static class ContactRowVO {
        private Long userId;
        private String userName;
        private String nickName;
        private String email;
        private String phonenumber;
        private String avatar;
        private String sex;
        private String remark;
        private Long deptId;
        private String deptName;
        private String postNames;
        private String status;
    }

    @Data
    public static class ContactPageVO {
        private Long total;
        private List<ContactRowVO> records;
    }

    @Data
    public static class FileDetailVO {
        private Long fileId;
        private Long tenantId;
        private String fileName;
        private String filePath;
        private String url;
        private String storageType;
        private Long fileSize;
        private String fileType;
        private String fileHash;
        private String accessType;
        private String bizType;
        private String bizId;
        private Long portalOwnerId;
        private String createBy;
        private LocalDateTime createTime;
    }
}
