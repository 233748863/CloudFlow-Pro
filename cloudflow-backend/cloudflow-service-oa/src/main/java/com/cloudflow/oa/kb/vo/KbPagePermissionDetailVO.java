package com.cloudflow.oa.kb.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 文档页面级权限详情 VO。
 */
@Data
public class KbPagePermissionDetailVO {

    private Long pageId;

    private String permissionMode;

    private String effectiveRole;

    private List<KbPermissionEntryVO> entries = new ArrayList<>();
}
