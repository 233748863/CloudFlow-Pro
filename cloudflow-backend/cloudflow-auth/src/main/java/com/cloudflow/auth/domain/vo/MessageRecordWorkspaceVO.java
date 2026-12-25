package com.cloudflow.auth.domain.vo;

import com.cloudflow.common.core.domain.PageResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息发送记录管理单接口聚合视图（分页记录 + SQL 聚合投递率统计）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageRecordWorkspaceVO {
    private PageResult<SysMessageRecordVO> page;
    private MessageStatisticsVO statistics;
}
