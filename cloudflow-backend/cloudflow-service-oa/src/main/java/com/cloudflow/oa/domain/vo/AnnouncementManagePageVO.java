package com.cloudflow.oa.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 公告管理分页视图对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AnnouncementManagePageVO {

    private List<AnnouncementVO> list;
    private Long total;
    private Long page;
    private Long size;
}
