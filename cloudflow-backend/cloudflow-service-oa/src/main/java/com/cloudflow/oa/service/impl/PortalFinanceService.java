package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.PortalFinanceAttachment;
import com.cloudflow.common.core.domain.PortalFinanceFile;
import com.cloudflow.common.core.domain.PortalFinanceState;
import com.cloudflow.common.core.domain.PortalFinanceVO;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.utils.PortalFinanceRules;
import com.cloudflow.common.security.portal.PortalIdentity;
import com.cloudflow.common.security.portal.PortalTokens;
import com.cloudflow.oa.mapper.OaFinancePublicationMapper;
import com.cloudflow.oa.service.remote.OaAuthReferenceClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PortalFinanceService {
    private final PortalTokens tokens;
    private final OaFinancePublicationMapper records;
    private final OaPortalIdentityVerifier portalIdentityVerifier;
    private final OaAuthReferenceClient authClient;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<PortalFinanceVO> list(String token, String keyword, int pageNum, int pageSize) {
        PortalIdentity identity = identity(token);
        if (pageNum < 1 || pageNum > 1_000_000 || pageSize < 1 || pageSize > 100
                || keyword != null && keyword.length() > 100) throw new ServiceException("财务记录查询条件无效", 400);
        return PageResult.build(records.opened(new Page<>(pageNum, pageSize), identity, keyword == null ? null : keyword.trim()));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PortalFinanceVO detail(String token, Long id) {
        PortalIdentity identity = identity(token);
        PortalFinanceState state = state(identity, id);
        PortalFinanceVO result = state.getRecord();
        result.setAttachments(publicFiles(identity, state));
        return result;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PortalFinanceFile file(String token, Long id, Long fileId) {
        PortalIdentity identity = identity(token);
        PortalFinanceState state = state(identity, id);
        if (fileId == null || fileId <= 0) throw unavailable();
        PortalFinanceAttachment attachment = publicFiles(identity, state).stream()
                .filter(file -> Objects.equals(file.getFileId(), fileId)).findFirst().orElseThrow(PortalFinanceService::unavailable);
        return new PortalFinanceFile("INVOICE", id, state.getPublicVersion(), attachment);
    }

    private List<PortalFinanceAttachment> publicFiles(PortalIdentity identity, PortalFinanceState state) {
        List<Long> selectedIds = PortalFinanceRules.storedFiles(state.getFileIdsJson());
        if (selectedIds.isEmpty()) {
            return List.of();
        }
        OaRemoteModels.FileBizQueryReq req = new OaRemoteModels.FileBizQueryReq();
        req.setTenantId(identity.tenantId());
        req.setBizType("PORTAL_FINANCE_INVOICE");
        req.setBizId(String.valueOf(state.getId()));
        req.setFileIds(selectedIds);
        req.setRequirePrivate(true);
        req.setRequireNoPortalOwner(true);
        R<List<OaRemoteModels.FileDetailVO>> response = authClient.listFilesByBiz(req);
        if (response == null || !response.isSuccess() || response.getData() == null) {
            return List.of();
        }
        return response.getData().stream()
                .sorted(Comparator.comparing(OaRemoteModels.FileDetailVO::getFileId))
                .map(file -> {
                    PortalFinanceAttachment attachment = new PortalFinanceAttachment();
                    attachment.setFileId(file.getFileId());
                    attachment.setFileName(file.getFileName());
                    attachment.setFileSize(file.getFileSize());
                    attachment.setExtension(file.getFileType());
                    return attachment;
                })
                .toList();
    }

    private PortalFinanceState state(PortalIdentity identity, Long id) {
        if (id == null || id <= 0) throw unavailable();
        PortalFinanceState state = records.portalDetail(identity, id);
        if (state == null) throw unavailable();
        return state;
    }

    private PortalIdentity identity(String token) {
        PortalIdentity identity = tokens.verify(token);
        if (identity == null || !Objects.equals(identity.tenantId(), UserContext.getTenantId())
                || !portalIdentityVerifier.isActive(identity)) {
            throw new ServiceException("门户登录状态已失效，请重新登录", 401);
        }
        return identity;
    }

    private static ServiceException unavailable() { return new ServiceException("财务记录不存在或尚未向客户公开", 404); }
}
