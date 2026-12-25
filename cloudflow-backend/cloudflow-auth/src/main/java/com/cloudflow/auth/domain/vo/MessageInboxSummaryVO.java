package com.cloudflow.auth.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 顶栏消息铃铛单接口聚合视图（未读汇总 + 最近 10 条站内消息/公告）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageInboxSummaryVO {
    private MessageUnreadSummaryVO unread;
    private List<MyMessageVO> recentMessages;
}
