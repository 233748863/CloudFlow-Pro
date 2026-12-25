package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * 公告/知识库文档阅读统计视图对象
 */
@Data
public class ReadStatsVO {

    private Integer expectedCount;
    private Integer readCount;
    private Integer unreadCount;
    private List<ReadUserVO> readUsers;
    private List<ReadUserVO> unreadUsers;
}
