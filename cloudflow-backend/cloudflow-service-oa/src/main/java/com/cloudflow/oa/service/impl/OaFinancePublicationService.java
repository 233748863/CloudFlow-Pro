package com.cloudflow.oa.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PortalFinancePublicationVO;
import com.cloudflow.common.core.domain.PortalFinanceState;
import com.cloudflow.common.core.domain.PortalFinanceAttachment;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.utils.PortalFinanceRules;
import com.cloudflow.common.security.service.PortalFinanceActor;
import com.cloudflow.oa.domain.dto.FinancePublicationConfirmRequest;
import com.cloudflow.oa.mapper.OaFinancePublicationMapper;
import com.cloudflow.oa.service.remote.RemoteFinanceFileService;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class OaFinancePublicationService {
    private final PortalFinanceActor actor;
    private final OaFinancePublicationMapper records;
    private final OaFinancePublicationWriter writer;
    private final RemoteFinanceFileService files;

    @Transactional(readOnly = true)
    public PortalFinancePublicationVO preview(Long id) {
        return view(require(id, false));
    }

    @Transactional(rollbackFor = Exception.class)
    public PortalFinancePublicationVO confirm(Long id, JsonNode body) {
        return confirmChange(id, PortalFinanceRules.change(body));
    }

    @Transactional(rollbackFor = Exception.class)
    public PortalFinancePublicationVO confirm(Long id, FinancePublicationConfirmRequest request) {
        return confirmChange(id, parseChange(request));
    }

    private PortalFinancePublicationVO confirmChange(Long id, PortalFinanceRules.Change change) {
        PortalFinanceState before = require(id, true);
        if (change.publish()) {
            if (!"ACTIVE".equals(before.getCustomerStatus())) throw new ServiceException("客户已停用，无法确认公开", 409);
            List<PortalFinanceAttachment> selected = records.availableFiles(UserContext.getTenantId(), id, UserContext.getUserName(), change.fileIds(), true);
            if (selected.size() != change.fileIds().size()) throw new ServiceException("只能选择本人在本单据下上传的有效票据", 400);
        }
        if (!PortalFinanceRules.unchanged(before, change)) {
            PortalFinanceRules.version(before, change);
            writer.persist(before, change);
        }
        return view(require(id, false));
    }

    private PortalFinanceRules.Change parseChange(FinancePublicationConfirmRequest request) {
        if (request == null || request.getVersion() == null || request.getVersion() < 0
                || request.getPublish() == null || request.getFileIds() == null) {
            throw new ServiceException("公开确认内容无效，请重新核对版本与所选票据", 400);
        }
        Set<Long> unique = new HashSet<>();
        List<Long> files = new ArrayList<>();
        for (String text : request.getFileIds()) {
            if (text == null || !text.matches("[1-9][0-9]{0,18}")) {
                throw new ServiceException("公开确认内容无效，请重新核对版本与所选票据", 400);
            }
            long fileId;
            try {
                fileId = Long.parseLong(text);
            } catch (NumberFormatException failure) {
                throw new ServiceException("公开确认内容无效，请重新核对版本与所选票据", 400);
            }
            if (!unique.add(fileId)) {
                throw new ServiceException("公开确认内容无效，请重新核对版本与所选票据", 400);
            }
            files.add(fileId);
        }
        files.sort(Long::compareTo);
        List<Long> sortedFiles = List.copyOf(files);
        if (!request.getPublish() && !sortedFiles.isEmpty()) {
            throw new ServiceException("公开确认内容无效，请重新核对版本与所选票据", 400);
        }
        return new PortalFinanceRules.Change(request.getVersion(), request.getPublish(), sortedFiles);
    }

    public PortalFinanceAttachment upload(Long id, MultipartFile file) {
        uploadScope(id);
        R<PortalFinanceAttachment> response;
        try {
            response = files.upload("INVOICE", id, file);
        } catch (RuntimeException failure) {
            throw new ServiceException("票据上传结果未确认，请核对已上传文件后重试", 503);
        }
        if (response == null || !response.isSuccess() || response.getData() == null)
            throw new ServiceException("票据上传结果未确认，请核对已上传文件后重试", 503);
        return response.getData();
    }

    public Long uploadScope(Long id) {
        PortalFinanceState state = require(id, false);
        if (!"ACTIVE".equals(state.getCustomerStatus())) throw new ServiceException("客户已停用，无法上传公开票据", 409);
        return state.getId();
    }

    private PortalFinancePublicationVO view(PortalFinanceState state) {
        return PortalFinanceRules.preview(state, records.availableFiles(UserContext.getTenantId(), state.getId(),
                UserContext.getUserName(), null, false));
    }

    private PortalFinanceState require(Long id, boolean locked) {
        actor.require();
        if (id == null || id <= 0) throw new ServiceException("单据不存在或无权访问", 404);
        PortalFinanceState state = records.state(UserContext.getTenantId(), id, locked);
        if (state == null) throw new ServiceException("单据不存在或无权访问", 404);
        return state;
    }
}
