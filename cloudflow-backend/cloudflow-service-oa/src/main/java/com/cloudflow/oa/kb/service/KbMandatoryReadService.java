package com.cloudflow.oa.kb.service;

import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.message.api.MessageSendRequest;
import com.cloudflow.common.message.api.MessageSender;
import com.cloudflow.oa.kb.dto.KbMandatoryRemindDTO;
import com.cloudflow.oa.kb.entity.OaKbPage;
import com.cloudflow.oa.kb.entity.OaKbReadReceipt;
import com.cloudflow.oa.kb.mapper.OaKbReadReceiptMapper;
import com.cloudflow.oa.kb.vo.KbMandatoryStatsVO;
import com.cloudflow.oa.kb.vo.KbReadReceiptVO;
import com.cloudflow.oa.kb.vo.KbRemindResultVO;
import com.cloudflow.oa.service.impl.OaRemoteReferenceService;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 知识文档强制必读签收台账、签收率统计与未读催办服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KbMandatoryReadService {

    public static final String ACK_PENDING = "PENDING";
    public static final String ACK_ACKNOWLEDGED = "ACKNOWLEDGED";

    private final OaKbReadReceiptMapper readReceiptMapper;
    private final OaRemoteReferenceService remoteReferenceService;
    private final MessageSender messageSender;
    private final ObjectMapper objectMapper;

    @Transactional(rollbackFor = Exception.class)
    public int generateReceiptsForPublishedPage(KbUserPrincipal operator, OaKbPage page) {
        if (page == null || !Integer.valueOf(1).equals(page.getMandatoryReadFlag())) {
            return 0;
        }
        String scopeType = StringUtils.hasText(page.getMandatoryScopeType())
                ? page.getMandatoryScopeType().trim().toUpperCase()
                : "ALL";
        List<Long> scopeIds = parseIdList(page.getMandatoryScopeIds());
        List<OaRemoteModels.UserOptionVO> targetUsers = resolveTargetUsers(operator.getTenantId(), scopeType, scopeIds);
        if (targetUsers.isEmpty()) {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now();
        int versionNo = page.getCurrentVersionNo() != null ? page.getCurrentVersionNo() : 1;
        int created = 0;
        Set<Long> seenUserIds = new LinkedHashSet<>();
        for (OaRemoteModels.UserOptionVO user : targetUsers) {
            if (user == null || user.getUserId() == null || !seenUserIds.add(user.getUserId())) {
                continue;
            }
            OaKbReadReceipt receipt = new OaKbReadReceipt();
            receipt.setTenantId(operator.getTenantId());
            receipt.setPageId(page.getPageId());
            receipt.setPageVersionNo(versionNo);
            receipt.setUserId(user.getUserId());
            receipt.setUserName(displayUserName(user));
            receipt.setDeptId(user.getDeptId());
            receipt.setDeptName(user.getDeptName() != null ? user.getDeptName() : "");
            receipt.setRequiredFlag(1);
            receipt.setAckStatus(ACK_PENDING);
            receipt.setDeleted(0);
            receipt.setVersion(0);
            receipt.setCreateBy(operator.getUserName());
            receipt.setCreateTime(now);
            receipt.setUpdateBy(operator.getUserName());
            receipt.setUpdateTime(now);
            readReceiptMapper.upsertReceipt(receipt);
            created++;
            sendMandatoryNoticeSafely(operator, user.getUserId(), page, "新必读制度待签收",
                    "请及时阅读并签收制度《" + page.getTitle() + "》（V" + versionNo + "）",
                    "PUBLISH_" + versionNo);
        }
        return created;
    }

    @Transactional(rollbackFor = Exception.class)
    public KbReadReceiptVO acknowledge(KbUserPrincipal user, OaKbPage page) {
        if (page == null || !"PUBLISHED".equalsIgnoreCase(page.getStatus())) {
            throw new ServiceException("仅已发布文档支持签收确认", 400);
        }
        int versionNo = page.getCurrentVersionNo() != null ? page.getCurrentVersionNo() : 1;
        LocalDateTime now = LocalDateTime.now();
        OaKbReadReceipt existing = readReceiptMapper.selectByPageVersionAndUser(
                user.getTenantId(), page.getPageId(), versionNo, user.getUserId());
        if (existing == null) {
            OaKbReadReceipt receipt = new OaKbReadReceipt();
            receipt.setTenantId(user.getTenantId());
            receipt.setPageId(page.getPageId());
            receipt.setPageVersionNo(versionNo);
            receipt.setUserId(user.getUserId());
            receipt.setUserName(user.getUserName());
            receipt.setDeptId(user.getDeptId());
            receipt.setDeptName(user.getDeptName());
            receipt.setRequiredFlag(Integer.valueOf(1).equals(page.getMandatoryReadFlag()) ? 1 : 0);
            receipt.setAckStatus(ACK_ACKNOWLEDGED);
            receipt.setAckTime(now);
            receipt.setDeleted(0);
            receipt.setVersion(0);
            receipt.setCreateBy(user.getUserName());
            receipt.setCreateTime(now);
            receipt.setUpdateBy(user.getUserName());
            receipt.setUpdateTime(now);
            readReceiptMapper.upsertReceipt(receipt);
            readReceiptMapper.acknowledgeReceipt(
                    user.getTenantId(), page.getPageId(), versionNo, user.getUserId(), now, user.getUserName(), now);
            existing = readReceiptMapper.selectByPageVersionAndUser(
                    user.getTenantId(), page.getPageId(), versionNo, user.getUserId());
            return toReceiptVO(existing != null ? existing : receipt);
        }
        if (!ACK_ACKNOWLEDGED.equalsIgnoreCase(existing.getAckStatus())) {
            readReceiptMapper.acknowledgeReceipt(
                    user.getTenantId(), page.getPageId(), versionNo, user.getUserId(), now, user.getUserName(), now);
            existing.setAckStatus(ACK_ACKNOWLEDGED);
            existing.setAckTime(now);
        }
        return toReceiptVO(existing);
    }

    public KbMandatoryStatsVO buildStats(Long tenantId, OaKbPage page) {
        int versionNo = page.getCurrentVersionNo() != null ? page.getCurrentVersionNo() : 1;
        List<OaKbReadReceipt> receipts = readReceiptMapper.selectByPageAndVersion(tenantId, page.getPageId(), versionNo);
        return calculateStats(page, receipts);
    }

    public KbMandatoryStatsVO calculateStats(OaKbPage page, List<OaKbReadReceipt> receipts) {
        int versionNo = page.getCurrentVersionNo() != null ? page.getCurrentVersionNo() : 1;
        List<KbReadReceiptVO> ackList = new ArrayList<>();
        List<KbReadReceiptVO> pendingList = new ArrayList<>();
        if (receipts != null) {
            for (OaKbReadReceipt receipt : receipts) {
                if (receipt == null) {
                    continue;
                }
                KbReadReceiptVO vo = toReceiptVO(receipt);
                if (ACK_ACKNOWLEDGED.equalsIgnoreCase(receipt.getAckStatus())) {
                    ackList.add(vo);
                } else {
                    pendingList.add(vo);
                }
            }
        }
        int ackCount = ackList.size();
        int pendingCount = pendingList.size();
        int totalCount = ackCount + pendingCount;
        BigDecimal ackRatePercent = totalCount == 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(ackCount)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(totalCount), 2, RoundingMode.HALF_UP);

        KbMandatoryStatsVO stats = new KbMandatoryStatsVO();
        stats.setPageId(page.getPageId());
        stats.setPageVersionNo(versionNo);
        stats.setMandatoryReadFlag(page.getMandatoryReadFlag());
        stats.setMandatoryScopeType(page.getMandatoryScopeType());
        stats.setMandatoryScopeIds(parseIdList(page.getMandatoryScopeIds()));
        stats.setReadDeadline(page.getReadDeadline());
        stats.setTotalCount(totalCount);
        stats.setAckCount(ackCount);
        stats.setPendingCount(pendingCount);
        stats.setAckRatePercent(ackRatePercent);
        stats.setAcknowledgedList(ackList);
        stats.setPendingList(pendingList);
        return stats;
    }

    @Transactional(rollbackFor = Exception.class)
    public KbRemindResultVO remindUnreadUsers(KbUserPrincipal operator, OaKbPage page, KbMandatoryRemindDTO dto) {
        if (!Integer.valueOf(1).equals(page.getMandatoryReadFlag())) {
            throw new ServiceException("当前文档未开启强制必读", 400);
        }
        int versionNo = page.getCurrentVersionNo() != null ? page.getCurrentVersionNo() : 1;
        List<OaKbReadReceipt> receipts = readReceiptMapper.selectByPageAndVersion(
                operator.getTenantId(), page.getPageId(), versionNo);
        Set<Long> filterUserIds = new LinkedHashSet<>();
        if (dto != null && dto.getUserIds() != null) {
            for (Long uid : dto.getUserIds()) {
                if (uid != null) {
                    filterUserIds.add(uid);
                }
            }
        }
        List<Long> targetUserIds = new ArrayList<>();
        if (receipts != null) {
            for (OaKbReadReceipt receipt : receipts) {
                if (receipt == null || !ACK_PENDING.equalsIgnoreCase(receipt.getAckStatus())) {
                    continue;
                }
                if (filterUserIds.isEmpty() || filterUserIds.contains(receipt.getUserId())) {
                    targetUserIds.add(receipt.getUserId());
                }
            }
        }
        LocalDateTime now = LocalDateTime.now();
        if (!targetUserIds.isEmpty()) {
            readReceiptMapper.updateLastRemindTime(
                    operator.getTenantId(),
                    page.getPageId(),
                    versionNo,
                    targetUserIds,
                    now,
                    operator.getUserName(),
                    now
            );
            String remark = dto != null && StringUtils.hasText(dto.getRemark()) ? "：" + dto.getRemark().trim() : "";
            String content = "您有强制必读制度《" + page.getTitle() + "》（V" + versionNo + "）尚未签收，请尽快阅读确认" + remark;
            String batchKey = "REMIND_" + versionNo + "_" + System.currentTimeMillis();
            for (Long uid : targetUserIds) {
                sendMandatoryNoticeSafely(operator, uid, page, "必读制度签收催办", content, batchKey);
            }
        }
        KbRemindResultVO result = new KbRemindResultVO();
        result.setPageId(page.getPageId());
        result.setRemindedCount(targetUserIds.size());
        result.setRemindedUserIds(targetUserIds);
        result.setRemindTime(now);
        return result;
    }

    public KbReadReceiptVO toReceiptVO(OaKbReadReceipt receipt) {
        if (receipt == null) {
            return null;
        }
        KbReadReceiptVO vo = new KbReadReceiptVO();
        vo.setId(receipt.getId());
        vo.setPageId(receipt.getPageId());
        vo.setPageVersionNo(receipt.getPageVersionNo());
        vo.setUserId(receipt.getUserId());
        vo.setUserName(receipt.getUserName());
        vo.setDeptId(receipt.getDeptId());
        vo.setDeptName(receipt.getDeptName());
        vo.setRequiredFlag(receipt.getRequiredFlag());
        vo.setAckStatus(receipt.getAckStatus());
        vo.setAckTime(receipt.getAckTime());
        vo.setLastRemindTime(receipt.getLastRemindTime());
        return vo;
    }

    public List<Long> parseIdList(String jsonOrCsv) {
        if (!StringUtils.hasText(jsonOrCsv)) {
            return Collections.emptyList();
        }
        String trimmed = jsonOrCsv.trim();
        try {
            if (trimmed.startsWith("[")) {
                List<Long> parsed = objectMapper.readValue(trimmed, new TypeReference<List<Long>>() {
                });
                return parsed == null ? Collections.emptyList() : parsed.stream().filter(Objects::nonNull).distinct().toList();
            }
        } catch (Exception ex) {
            log.debug("解析必读范围 JSON 失败，回退逗号分隔解析: {}", trimmed);
        }
        List<Long> ids = new ArrayList<>();
        for (String token : trimmed.replace("[", "").replace("]", "").split(",")) {
            if (StringUtils.hasText(token)) {
                try {
                    ids.add(Long.valueOf(token.trim()));
                } catch (NumberFormatException ignored) {
                    // ignore invalid token
                }
            }
        }
        return ids;
    }

    public String serializeIdList(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        List<Long> clean = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (clean.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(clean);
        } catch (Exception ex) {
            throw new ServiceException("序列化ID列表失败", 500);
        }
    }

    private List<OaRemoteModels.UserOptionVO> resolveTargetUsers(Long tenantId, String scopeType, List<Long> scopeIds) {
        try {
            if ("ALL".equals(scopeType)) {
                return remoteReferenceService.listAllUsers(tenantId, false);
            }
            if ("DEPT".equals(scopeType)) {
                return remoteReferenceService.listUsersByDepts(tenantId, scopeIds, false);
            }
            if ("USER".equals(scopeType)) {
                return remoteReferenceService.listUsersByIds(tenantId, scopeIds, false);
            }
            return Collections.emptyList();
        } catch (RuntimeException ex) {
            log.warn("解析必读范围人员失败，返回空名单避免阻断发布: tenantId={}, scopeType={}, err={}",
                    tenantId, scopeType, ex.getMessage());
            return Collections.emptyList();
        }
    }

    private void sendMandatoryNoticeSafely(KbUserPrincipal operator,
                                           Long recipientId,
                                           OaKbPage page,
                                           String title,
                                           String content,
                                           String checkpoint) {
        if (recipientId == null || messageSender == null) {
            return;
        }
        try {
            MessageSendRequest request = MessageSendRequest.legacy(
                    recipientId, title, content, "2", operator.getUserId(), operator.getUserName());
            request.setBizType("OA_KB_MANDATORY");
            request.setBizId(String.valueOf(page.getPageId()));
            request.setLinkUrl("/oa/knowledge?spaceId=" + page.getSpaceId() + "&pageId=" + page.getPageId());
            request.setDeduplicationKey(operator.getTenantId() + ":OA_KB_MANDATORY:" + page.getPageId()
                    + ":" + checkpoint + ":" + recipientId);
            messageSender.send(request);
        } catch (RuntimeException ex) {
            log.warn("发送必读制度消息通知失败，已忽略避免回滚签收台账: pageId={}, userId={}, err={}",
                    page.getPageId(), recipientId, ex.getMessage());
        }
    }

    private String displayUserName(OaRemoteModels.UserOptionVO user) {
        if (StringUtils.hasText(user.getNickName())) {
            return user.getNickName();
        }
        if (StringUtils.hasText(user.getUserName())) {
            return user.getUserName();
        }
        return String.valueOf(user.getUserId());
    }
}
