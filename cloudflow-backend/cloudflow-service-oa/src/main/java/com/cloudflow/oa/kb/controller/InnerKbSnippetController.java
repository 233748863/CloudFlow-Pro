package com.cloudflow.oa.kb.controller;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.oa.kb.service.KbSpaceService;
import com.cloudflow.oa.kb.vo.KbSnippetVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 内部知识话术检索接口，供 CRM 客服工单按关键词检索已发布且开放话术标记的标准文档片段。
 */
@RestController
@RequestMapping("/inner/oa/knowledge")
@RequiredArgsConstructor
public class InnerKbSnippetController {

    private final KbSpaceService kbSpaceService;

    @Inner
    @GetMapping("/snippets")
    public R<List<KbSnippetVO>> searchSnippets(@RequestParam(value = "keyword", required = false) String keyword,
                                               @RequestParam(value = "tenantId", required = false) Long tenantId,
                                               @RequestParam(value = "limit", defaultValue = "10") Integer limit) {
        return R.ok(kbSpaceService.searchCrmSnippets(tenantId, keyword, limit));
    }
}
