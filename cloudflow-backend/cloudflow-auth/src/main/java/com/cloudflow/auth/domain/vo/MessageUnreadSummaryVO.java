package com.cloudflow.auth.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前用户各分类未读消息数聚合视图（单次 GROUP BY 统计）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageUnreadSummaryVO {
    private long total;
    private long todo;
    private long cc;
    private long announcement;
    private long system;
    private long bizReminder;
}
