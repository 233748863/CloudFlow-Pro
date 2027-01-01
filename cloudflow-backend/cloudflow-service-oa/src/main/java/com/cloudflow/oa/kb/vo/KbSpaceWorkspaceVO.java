package com.cloudflow.oa.kb.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 知识空间工作台聚合 VO（单接口返回空间摘要、用户权限等级、待签必读数与文档树）。
 */
@Data
public class KbSpaceWorkspaceVO {

    private KbSpaceVO space;

    private String effectiveRole;

    private Integer pendingMandatoryCount;

    private Integer totalPageCount;

    private List<KbPageTreeNodeVO> tree = new ArrayList<>();
}
