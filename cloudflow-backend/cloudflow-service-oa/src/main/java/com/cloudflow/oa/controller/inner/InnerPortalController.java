package com.cloudflow.oa.controller.inner;

import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.PortalContractVO;
import com.cloudflow.common.core.domain.PortalFinanceFile;
import com.cloudflow.common.core.domain.PortalFinanceVO;
import com.cloudflow.common.core.domain.PortalKnowledgeFile;
import com.cloudflow.common.core.domain.PortalKnowledgeVO;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.security.portal.PortalTokens;
import com.cloudflow.oa.service.impl.OaFinancePublicationService;
import com.cloudflow.oa.service.impl.PortalContractService;
import com.cloudflow.oa.service.impl.PortalFinanceService;
import com.cloudflow.oa.service.impl.PortalKnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * OA 内部门户统一接口（合同 / 财务 / 知识库门户公开与上传范围）
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/inner/oa")
public class InnerPortalController {

    private final PortalContractService contracts;
    private final PortalFinanceService finance;
    private final PortalKnowledgeService knowledge;
    private final OaFinancePublicationService publication;

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/portal/contract/list")
    public R<PageResult<PortalContractVO>> listContracts(@RequestHeader(PortalTokens.HEADER) String token,
            @RequestParam(required = false) String keyword, @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(contracts.list(token, keyword, pageNum, pageSize));
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/portal/contract/{id}")
    public R<PortalContractVO> contractDetail(@RequestHeader(PortalTokens.HEADER) String token, @PathVariable Long id) {
        return R.ok(contracts.detail(token, id));
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/portal/finance/list")
    public R<PageResult<PortalFinanceVO>> listFinance(@RequestHeader(PortalTokens.HEADER) String token,
            @RequestParam(required = false) String keyword, @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(finance.list(token, keyword, pageNum, pageSize));
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/portal/finance/{id}")
    public R<PortalFinanceVO> financeDetail(@RequestHeader(PortalTokens.HEADER) String token, @PathVariable Long id) {
        return R.ok(finance.detail(token, id));
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/portal/finance/{id}/files/{fileId}")
    public R<PortalFinanceFile> financeFile(@RequestHeader(PortalTokens.HEADER) String token,
            @PathVariable Long id, @PathVariable Long fileId) {
        return R.ok(finance.file(token, id, fileId));
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/finance-publication/{id}/upload-scope")
    public R<Long> financePublicationUploadScope(@PathVariable Long id) {
        return R.ok(publication.uploadScope(id));
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/portal/knowledge/list")
    public R<PageResult<PortalKnowledgeVO>> listKnowledge(@RequestHeader(PortalTokens.HEADER) String token,
            @RequestParam(required = false) String keyword, @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(knowledge.list(token, keyword, pageNum, pageSize));
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/portal/knowledge/{id}")
    public R<PortalKnowledgeVO> knowledgeDetail(@RequestHeader(PortalTokens.HEADER) String token, @PathVariable Long id) {
        return R.ok(knowledge.detail(token, id));
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/portal/knowledge/{id}/files/{fileId}")
    public R<PortalKnowledgeFile> knowledgeFile(@RequestHeader(PortalTokens.HEADER) String token,
            @PathVariable Long id, @PathVariable Long fileId, @RequestParam Long versionId) {
        return R.ok(knowledge.file(token, id, versionId, fileId));
    }
}
