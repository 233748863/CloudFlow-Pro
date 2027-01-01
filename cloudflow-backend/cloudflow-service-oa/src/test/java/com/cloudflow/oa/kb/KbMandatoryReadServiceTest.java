package com.cloudflow.oa.kb;

import com.cloudflow.common.message.api.MessageSendRequest;
import com.cloudflow.common.message.api.MessageSender;
import com.cloudflow.oa.kb.dto.KbMandatoryRemindDTO;
import com.cloudflow.oa.kb.entity.OaKbPage;
import com.cloudflow.oa.kb.entity.OaKbReadReceipt;
import com.cloudflow.oa.kb.mapper.OaKbReadReceiptMapper;
import com.cloudflow.oa.kb.service.KbMandatoryReadService;
import com.cloudflow.oa.kb.service.KbUserPrincipal;
import com.cloudflow.oa.kb.vo.KbMandatoryStatsVO;
import com.cloudflow.oa.kb.vo.KbRemindResultVO;
import com.cloudflow.oa.service.impl.OaRemoteReferenceService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 强制必读签收率统计与未读人员催办单元测试。
 */
class KbMandatoryReadServiceTest {

    private OaKbReadReceiptMapper readReceiptMapper;
    private OaRemoteReferenceService remoteReferenceService;
    private MessageSender messageSender;
    private KbMandatoryReadService service;

    @BeforeEach
    void setUp() {
        readReceiptMapper = mock(OaKbReadReceiptMapper.class);
        remoteReferenceService = mock(OaRemoteReferenceService.class);
        messageSender = mock(MessageSender.class);
        service = new KbMandatoryReadService(readReceiptMapper, remoteReferenceService, messageSender, new ObjectMapper());
    }

    @Test
    void calculatesSixtyPercentAckRateAndSeparatesPendingUsers() {
        OaKbPage page = buildMandatoryPage(501L, 2);
        List<OaKbReadReceipt> receipts = List.of(
                buildReceipt(1L, 501L, 2, 1001L, "张三", "ACKNOWLEDGED"),
                buildReceipt(2L, 501L, 2, 1002L, "李四", "ACKNOWLEDGED"),
                buildReceipt(3L, 501L, 2, 1003L, "王五", "ACKNOWLEDGED"),
                buildReceipt(4L, 501L, 2, 1004L, "赵六", "PENDING"),
                buildReceipt(5L, 501L, 2, 1005L, "钱七", "PENDING")
        );

        KbMandatoryStatsVO stats = service.calculateStats(page, receipts);

        assertEquals(5, stats.getTotalCount());
        assertEquals(3, stats.getAckCount());
        assertEquals(2, stats.getPendingCount());
        assertEquals(new BigDecimal("60.00"), stats.getAckRatePercent());
        assertEquals(3, stats.getAcknowledgedList().size());
        assertEquals(2, stats.getPendingList().size());
        assertEquals(List.of(1004L, 1005L),
                stats.getPendingList().stream().map(item -> item.getUserId()).toList());
    }

    @Test
    void returnsZeroRateWhenNoReceiptsExist() {
        OaKbPage page = buildMandatoryPage(502L, 1);
        KbMandatoryStatsVO stats = service.calculateStats(page, Collections.emptyList());

        assertEquals(0, stats.getTotalCount());
        assertEquals(0, stats.getAckCount());
        assertEquals(0, stats.getPendingCount());
        assertEquals(new BigDecimal("0.00"), stats.getAckRatePercent());
    }

    @Test
    void remindUnreadUsersOnlyTargetsPendingReceiptsAndDispatchesMessages() {
        OaKbPage page = buildMandatoryPage(503L, 1);
        List<OaKbReadReceipt> receipts = List.of(
                buildReceipt(1L, 503L, 1, 1001L, "张三", "ACKNOWLEDGED"),
                buildReceipt(2L, 503L, 1, 1004L, "赵六", "PENDING"),
                buildReceipt(3L, 503L, 1, 1005L, "钱七", "PENDING")
        );
        when(readReceiptMapper.selectByPageAndVersion(100000L, 503L, 1)).thenReturn(receipts);

        KbUserPrincipal admin = new KbUserPrincipal(100000L, 1L, "admin", 1L, "总部", Set.of("admin"));
        KbMandatoryRemindDTO dto = new KbMandatoryRemindDTO();
        dto.setRemark("请在周五前完成签收");

        KbRemindResultVO result = service.remindUnreadUsers(admin, page, dto);

        assertEquals(2, result.getRemindedCount());
        assertEquals(List.of(1004L, 1005L), result.getRemindedUserIds());
        verify(readReceiptMapper).updateLastRemindTime(
                eq(100000L), eq(503L), eq(1), eq(List.of(1004L, 1005L)),
                any(LocalDateTime.class), eq("admin"), any(LocalDateTime.class));
        verify(messageSender, times(2)).send(any(MessageSendRequest.class));
    }

    private OaKbPage buildMandatoryPage(Long pageId, int versionNo) {
        OaKbPage page = new OaKbPage();
        page.setPageId(pageId);
        page.setTenantId(100000L);
        page.setSpaceId(10L);
        page.setTitle("信息安全管理制度");
        page.setMandatoryReadFlag(1);
        page.setMandatoryScopeType("DEPT");
        page.setMandatoryScopeIds("[10]");
        page.setStatus("PUBLISHED");
        page.setCurrentVersionNo(versionNo);
        return page;
    }

    private OaKbReadReceipt buildReceipt(Long id, Long pageId, int versionNo, Long userId, String userName, String ackStatus) {
        OaKbReadReceipt receipt = new OaKbReadReceipt();
        receipt.setId(id);
        receipt.setTenantId(100000L);
        receipt.setPageId(pageId);
        receipt.setPageVersionNo(versionNo);
        receipt.setUserId(userId);
        receipt.setUserName(userName);
        receipt.setDeptId(10L);
        receipt.setDeptName("研发部");
        receipt.setRequiredFlag(1);
        receipt.setAckStatus(ackStatus);
        if ("ACKNOWLEDGED".equals(ackStatus)) {
            receipt.setAckTime(LocalDateTime.now());
        }
        return receipt;
    }
}
