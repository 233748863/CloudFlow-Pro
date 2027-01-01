package com.cloudflow.oa.kb.dto;

import lombok.Data;

/**
 * 知识页面在文档树中移动/重排 DTO。
 */
@Data
public class KbPageMoveDTO {

    private Long targetSpaceId;

    private Long targetParentPageId;

    private Integer sortNo;

    private Integer version;
}
