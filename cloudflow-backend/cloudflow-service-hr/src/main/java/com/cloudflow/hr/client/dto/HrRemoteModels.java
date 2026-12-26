package com.cloudflow.hr.client.dto;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.Data;

public final class HrRemoteModels {

    private static final DateTimeFormatter SPACE_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static class FlexibleLocalDateTimeDeserializer extends JsonDeserializer<LocalDateTime> {
        @Override
        public LocalDateTime deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            String text = parser.getValueAsString();
            if (text == null) {
                return null;
            }
            String trimmed = text.trim();
            if (trimmed.isEmpty()) {
                return null;
            }
            if (trimmed.indexOf('T') >= 0) {
                return LocalDateTime.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            }
            if (trimmed.length() == 19) {
                return LocalDateTime.parse(trimmed, SPACE_DATE_TIME);
            }
            return LocalDateTime.parse(trimmed.replace(' ', 'T'), DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        }
    }

    private HrRemoteModels() {
    }

    @Data
    public static class DictDataVO {
        private String dictType;
        private String dictValue;
        private String dictLabel;
        private Integer dictSort;
    }

    @Data
    public static class PostVO {
        private Long postId;
        private String postCode;
        private String postName;
        private String status;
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
        private Integer triplePayFlag;
        private Integer yearNo;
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
        @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
        private LocalDateTime sendTime;
        @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
        private LocalDateTime createTime;
        @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
        private LocalDateTime updateTime;
        @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
        private LocalDateTime readTime;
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
        @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
        private LocalDateTime createTime;
    }

    @Data
    public static class UserIdsReq {
        private Long tenantId;
        private List<Long> userIds;
        private boolean includeInactive;
    }

    @Data
    public static class DeptQueryReq {
        private Long tenantId;
        private boolean onlyActive;
        private Long deptId;
        private List<Long> deptIds;
    }

    @Data
    public static class PermissionUsersReq {
        private Long tenantId;
        private String permission;
        private Long deptId;
        private Long userId;
        private boolean includeAdmin = true;
    }

    @Data
    public static class FileInsertReq {
        private Long tenantId;
        private String fileName;
        private String filePath;
        private String url;
        private Long fileSize;
        private String fileType;
        private String fileHash;
        private String createBy;
        private String remark;
    }

    @Data
    public static class FileBizQueryReq {
        private Long tenantId;
        private String fileType;
        private String bizType;
        private String bizId;
        private List<String> bizIds;
        private List<Long> fileIds;
        private String fileHash;
        private String createBy;
        private boolean requireEmptyUrl;
        private boolean requirePrivate;
        private boolean requireNoPortalOwner;
    }

    @Data
    public static class FileCountOwnedReq {
        private Long tenantId;
        private String owner;
        private String fileType;
        private List<Long> fileIds;
    }

    @Data
    public static class FileBindReq {
        private Long tenantId;
        private Long fileId;
        private String fileType;
        private String targetBizType;
        private String targetBizId;
        private String expectedBizType;
        private String expectedBizId;
        private String fileHash;
        private String owner;
        private boolean requirePrivate;
        private boolean requireEmptyUrl = true;
        private boolean requireNoPortalOwner;
        private boolean requireUnbound = true;
    }

    @Data
    public static class FileRetireReq {
        private Long tenantId;
        private Long fileId;
        private String fileType;
        private String bizType;
        private String bizId;
    }

    @Data
    public static class FileHashMatchReq {
        private Long tenantId;
        private String fileType;
        private String fileHash;
        private List<Long> fileIds;
    }

    @Data
    public static class WfDefinitionVO {
        private String definitionId;
        private String modelJson;
        private Integer version;
        private Integer lockVersion;
    }

    @Data
    public static class WfInstanceVO {
        private String instanceId;
        private String definitionId;
        private String businessKey;
        private String status;
        private Long startUserId;
        private String variables;
        @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
        private LocalDateTime createTime;
        @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
        private LocalDateTime updateTime;
        @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
        private LocalDateTime endTime;
    }

    @Data
    public static class WfInstanceCheckReq {
        private Long tenantId;
        private String instanceId;
        private Long startUserId;
        private String definitionId;
        private String businessKey;
        private String businessType;
        private String businessId;
        private Long settlementId;
        private Integer settlementRevision;
        private boolean forUpdate;
    }

    @Data
    public static class WfDecisionCheckReq {
        private Long tenantId;
        private String instanceId;
        private String status;
        private Long actor;
        private String businessType;
        private String businessId;
        private String nodeId;
        private String mode;
    }

    @Data
    public static class WfTaskBusinessReq {
        private Long tenantId;
        private String taskId;
        private Long userId;
        private String businessType;
        private boolean requireTodo;
        private String mode;
    }

    @Data
    public static class WfTaskBusinessVO {
        private String instanceId;
        private String taskId;
        private String nodeKey;
        private String status;
        private String instanceStatus;
        private String businessType;
        private String businessId;
    }

    @Data
    public static class OaPaymentSourceVO {
        private Long paymentId;
        private Long userId;
        private String payeeName;
        private String sourceBizType;
        private Long sourceBizId;
        private java.math.BigDecimal amount;
        private String status;
        private Integer deleted;
    }
}
