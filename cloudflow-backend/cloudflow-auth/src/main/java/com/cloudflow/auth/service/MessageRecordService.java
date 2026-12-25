package com.cloudflow.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.auth.domain.SysMessageRecord;
import com.cloudflow.auth.domain.dto.MarkReadDTO;
import com.cloudflow.auth.domain.dto.MessageRecordQuery;
import com.cloudflow.auth.domain.dto.ResendResultVO;
import com.cloudflow.auth.domain.vo.MessageInboxSummaryVO;
import com.cloudflow.auth.domain.vo.MessageRecordWorkspaceVO;
import com.cloudflow.auth.domain.vo.MessageStatisticsVO;
import com.cloudflow.auth.domain.vo.MessageUnreadSummaryVO;
import com.cloudflow.auth.domain.vo.MyMessageVO;
import com.cloudflow.auth.domain.vo.SysMessageRecordVO;
import com.cloudflow.auth.mapper.SysMessageRecordMapper;
import com.cloudflow.auth.message.MessageDeliveryService;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.message.api.MessageReceiver;
import com.cloudflow.common.message.api.MessageSendRequest;
import com.cloudflow.common.message.api.MessageSender;
import com.cloudflow.common.message.constant.MessageCategory;
import com.cloudflow.common.message.constant.MessageChannelType;
import com.cloudflow.common.message.security.MessageSecretCipher;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 消息记录查询、SQL 聚合统计与已读服务。
 */
@Service
@RequiredArgsConstructor
public class MessageRecordService extends ServiceImpl<SysMessageRecordMapper, SysMessageRecord> {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final MessageSender messageSender;
    private final MessageSecretCipher secretCipher;
    private final MessageDeliveryService deliveryService;

    public MessageRecordWorkspaceVO workspace(MessageRecordQuery query, int pageNum, int pageSize) {
        PageResult<SysMessageRecordVO> page = list(query, pageNum, pageSize);
        MessageStatisticsVO stats = statistics(
                query == null ? null : query.getBeginTime(),
                query == null ? null : query.getEndTime());
        return MessageRecordWorkspaceVO.builder()
                .page(page)
                .statistics(stats)
                .build();
    }

    public PageResult<SysMessageRecordVO> list(MessageRecordQuery query, int pageNum, int pageSize) {
        String channelType = query == null || !StringUtils.hasText(query.getChannelType())
                ? null : query.getChannelType().trim().toUpperCase(Locale.ROOT);
        String sendStatus = query == null || !StringUtils.hasText(query.getSendStatus())
                ? null : query.getSendStatus().trim().toUpperCase(Locale.ROOT);
        LocalDateTime begin = parseOptionalBegin(query == null ? null : query.getBeginTime());
        EndBoundary end = parseOptionalEnd(query == null ? null : query.getEndTime());
        int safePage = Math.max(1, pageNum);
        int safeSize = Math.max(1, Math.min(200, pageSize));
        Page<SysMessageRecord> result = baseMapper.selectRecordPage(
                new Page<>(safePage, safeSize),
                tenantId(),
                channelType,
                sendStatus,
                query == null ? null : query.getTemplateCode(),
                query == null ? null : query.getBizType(),
                query == null ? null : query.getReceiverId(),
                begin,
                end.time(),
                end.exclusive());
        List<SysMessageRecordVO> rows = result.getRecords().stream().map(this::toRecordVO).toList();
        Map<Long, Long> deliveryIds = deliveryService.deliveryIds(
                tenantId(), rows.stream().map(SysMessageRecordVO::getRecordId).toList());
        rows.forEach(row -> row.setDeliveryId(deliveryIds.get(row.getRecordId())));
        return PageResult.of(rows, result.getTotal(), (int) result.getCurrent(), (int) result.getSize());
    }

    public PageResult<MyMessageVO> mine(String category, Integer readFlag, String beginTime, String endTime,
                                        int pageNum, int pageSize) {
        String normalizedCategory = StringUtils.hasText(category)
                ? category.trim().toUpperCase(Locale.ROOT) : null;
        LocalDateTime begin = parseOptionalBegin(beginTime);
        EndBoundary end = parseOptionalEnd(endTime);
        int safePage = Math.max(1, pageNum);
        int safeSize = Math.max(1, Math.min(200, pageSize));
        Page<SysMessageRecord> result = baseMapper.selectMinePage(
                new Page<>(safePage, safeSize),
                tenantId(),
                currentUserId(),
                normalizedCategory,
                readFlag,
                begin,
                end.time(),
                end.exclusive());
        List<MyMessageVO> rows = result.getRecords().stream().map(this::toMineVO).toList();
        return PageResult.of(rows, result.getTotal(), (int) result.getCurrent(), (int) result.getSize());
    }

    public MessageInboxSummaryVO inboxSummary(int limit) {
        int safeLimit = Math.max(1, Math.min(50, limit));
        MessageUnreadSummaryVO unread = unreadSummary();
        PageResult<MyMessageVO> recent = mine(null, null, null, null, 1, safeLimit);
        return MessageInboxSummaryVO.builder()
                .unread(unread)
                .recentMessages(recent.getItems())
                .build();
    }

    public MyMessageVO detailMine(Long recordId) {
        SysMessageRecord record = baseMapper.selectMineDetail(tenantId(), currentUserId(), recordId);
        if (record == null) {
            throw new ServiceException("消息不存在或无权访问", 403);
        }
        return toMineVO(record);
    }

    @Transactional(rollbackFor = Exception.class)
    public void markRead(MarkReadDTO dto) {
        Long userId = currentUserId();
        boolean hasIds = dto != null && dto.getRecordIds() != null && !dto.getRecordIds().isEmpty();
        boolean hasCategory = dto != null && StringUtils.hasText(dto.getCategory());
        boolean markAll = dto != null && Boolean.TRUE.equals(dto.getAll());
        if (!hasIds && !hasCategory && !markAll) {
            return;
        }
        List<Long> recordIds = hasIds ? dto.getRecordIds() : null;
        String category = hasCategory ? dto.getCategory().trim().toUpperCase(Locale.ROOT) : null;
        baseMapper.markReadByCondition(tenantId(), userId, recordIds, category, LocalDateTime.now());
    }

    public MessageUnreadSummaryVO unreadSummary() {
        List<Map<String, Object>> rows = baseMapper.selectUnreadCountsByCategory(tenantId(), currentUserId());
        long total = 0L;
        long todo = 0L;
        long cc = 0L;
        long announcement = 0L;
        long system = 0L;
        long bizReminder = 0L;
        for (Map<String, Object> row : rows) {
            String category = row.get("category") == null ? "" : String.valueOf(row.get("category")).toUpperCase(Locale.ROOT);
            long count = toLong(row.get("cnt"));
            total += count;
            switch (category) {
                case "TODO" -> todo = count;
                case "CC" -> cc = count;
                case "ANNOUNCEMENT" -> announcement = count;
                case "SYSTEM" -> system = count;
                case "BIZ_REMINDER" -> bizReminder = count;
                default -> { }
            }
        }
        return MessageUnreadSummaryVO.builder()
                .total(total)
                .todo(todo)
                .cc(cc)
                .announcement(announcement)
                .system(system)
                .bizReminder(bizReminder)
                .build();
    }

    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "人工重新登记消息发送", highRisk = true)
    public ResendResultVO resend(List<Long> recordIds) {
        if (recordIds == null || recordIds.isEmpty()) {
            return ResendResultVO.builder().requested(0).accepted(0).build();
        }
        int accepted = 0;
        for (Long id : recordIds) {
            SysMessageRecord record = getOne(new LambdaQueryWrapper<SysMessageRecord>()
                    .eq(SysMessageRecord::getRecordId, id).eq(SysMessageRecord::getTenantId, tenantId()));
            if (record == null || !"FAILED".equals(record.getSendStatus())) {
                continue;
            }
            if (!"INTERNAL".equals(record.getChannelType()) || deliveryService.findByRecord(tenantId(), record.getRecordId()) != null) {
                if (deliveryService.requestResend(tenantId(), record.getRecordId())) {
                    accepted++;
                }
                continue;
            }
            MessageChannelType channel;
            try {
                channel = MessageChannelType.valueOf(record.getChannelType() == null
                        ? "" : record.getChannelType().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                continue;
            }
            MessageCategory category;
            try {
                category = MessageCategory.valueOf(record.getMessageCategory() == null
                        ? "" : record.getMessageCategory().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                category = MessageCategory.SYSTEM;
            }
            MessageReceiver receiver = MessageReceiver.builder()
                    .receiverType(record.getReceiverType())
                    .receiverId(record.getReceiverId())
                    .receiverName(record.getReceiverName())
                    .receiverAddress(decryptAddress(record.getReceiverAddrCipher()))
                    .build();
            if (receiver.getReceiverId() == null && !StringUtils.hasText(receiver.getReceiverAddress())) {
                continue;
            }
            messageSender.send(MessageSendRequest.builder()
                    .templateCode(record.getTemplateCode())
                    .channelTypes(List.of(channel))
                    .receivers(List.of(receiver))
                    .category(category)
                    .bizType(record.getBizType())
                    .bizId(record.getBizId())
                    .traceId(record.getTraceId())
                    .linkUrl(record.getLinkUrl())
                    .title(record.getTitle())
                    .content(record.getContent())
                    .renderedContent(true)
                    .forceSend(true)
                    .resendFromId(record.getRecordId())
                    .build());
            accepted++;
        }
        return ResendResultVO.builder().requested(recordIds.size()).accepted(accepted).build();
    }

    public MessageStatisticsVO statistics(String beginTime, String endTime) {
        LocalDateTime begin = parseOptionalBegin(beginTime);
        EndBoundary end = parseOptionalEnd(endTime);
        Long tid = tenantId();

        Map<String, Object> overview = baseMapper.selectStatisticsOverview(tid, begin, end.time(), end.exclusive());
        long total = overview == null ? 0L : toLong(overview.get("total"));
        long success = overview == null ? 0L : toLong(overview.get("success_cnt"));
        long failed = overview == null ? 0L : toLong(overview.get("failed_cnt"));
        long unknown = overview == null ? 0L : toLong(overview.get("unknown_cnt"));

        MessageStatisticsVO result = new MessageStatisticsVO();
        result.setTotal(total);
        result.setSuccess(success);
        result.setFailed(failed);
        result.setUnknown(unknown);
        result.setSuccessRate(total == 0L ? 0D : (double) success / total);
        result.setChannelSuccessRates(toRateMap(baseMapper.selectChannelSuccessStats(tid, begin, end.time(), end.exclusive())));
        result.setTemplateSuccessRates(toRateMap(baseMapper.selectTemplateSuccessStats(tid, begin, end.time(), end.exclusive())));

        List<MessageStatisticsVO.FailureReasonVO> top = new ArrayList<>();
        for (Map<String, Object> row : baseMapper.selectTopFailureReasons(tid, begin, end.time(), end.exclusive())) {
            MessageStatisticsVO.FailureReasonVO item = new MessageStatisticsVO.FailureReasonVO();
            item.setReason(row.get("reason") == null ? "" : String.valueOf(row.get("reason")));
            item.setCount(toLong(row.get("cnt")));
            top.add(item);
        }
        result.setTopFailureReasons(top);
        return result;
    }

    private Map<String, Double> toRateMap(List<Map<String, Object>> rows) {
        Map<String, Double> map = new LinkedHashMap<>();
        if (rows == null) {
            return map;
        }
        for (Map<String, Object> row : rows) {
            Object keyObj = row.get("group_key");
            if (keyObj == null) {
                continue;
            }
            long total = toLong(row.get("total_cnt"));
            long success = toLong(row.get("success_cnt"));
            map.put(String.valueOf(keyObj), total == 0L ? 0D : (double) success / total);
        }
        return map;
    }

    private long toLong(Object val) {
        if (val instanceof Number number) {
            return number.longValue();
        }
        if (val != null) {
            try {
                return Long.parseLong(String.valueOf(val));
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }
        return 0L;
    }

    private MyMessageVO toMineVO(SysMessageRecord source) {
        MyMessageVO target = new MyMessageVO();
        BeanUtils.copyProperties(source, target);
        target.setSenderName(source.getCreateBy());
        return target;
    }

    private SysMessageRecordVO toRecordVO(SysMessageRecord source) {
        SysMessageRecordVO target = new SysMessageRecordVO();
        BeanUtils.copyProperties(source, target);
        return target;
    }

    private LocalDateTime parseOptionalBegin(String beginTime) {
        return StringUtils.hasText(beginTime) ? parseDateTime(beginTime) : null;
    }

    private EndBoundary parseOptionalEnd(String endTime) {
        if (!StringUtils.hasText(endTime)) {
            return new EndBoundary(null, false);
        }
        LocalDateTime parsed = parseDateTime(endTime);
        if (endTime.length() == 10) {
            return new EndBoundary(parsed.plusDays(1), true);
        }
        return new EndBoundary(parsed, false);
    }

    private record EndBoundary(LocalDateTime time, boolean exclusive) { }

    private LocalDateTime parseDateTime(String value) {
        try {
            return LocalDateTime.parse(value, DATE_TIME);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDate.parse(value).atStartOfDay();
            } catch (DateTimeParseException e) {
                throw new ServiceException("时间格式应为 yyyy-MM-dd HH:mm:ss");
            }
        }
    }

    private String decryptAddress(String cipherText) {
        if (!StringUtils.hasText(cipherText)) {
            return null;
        }
        try {
            return secretCipher.decrypt(cipherText);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private Long tenantId() {
        return UserContext.getTenantId() == null ? 100000L : UserContext.getTenantId();
    }

    private Long currentUserId() {
        if (UserContext.getUserId() == null) {
            throw new ServiceException("登录用户不存在", 401);
        }
        return UserContext.getUserId();
    }
}
