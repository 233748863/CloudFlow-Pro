package com.cloudflow.oa.service.impl;

import com.cloudflow.common.core.domain.PortalKnowledgeVO;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.oa.domain.KnowledgeDocument;
import com.cloudflow.oa.mapper.KnowledgeExternalMapper;
import com.cloudflow.oa.service.remote.OaAuthReferenceClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class KnowledgeExternalAttachments {
    private final KnowledgeExternalMapper knowledge;
    private final OaRemoteReferenceService remoteReferenceService;
    private final OaAuthReferenceClient authReferenceClient;

    public List<PortalKnowledgeVO.Attachment> candidates(Long tenantId, Long documentId, String references) {
        List<Long> ids = KnowledgeAttachmentRules.references(references);
        if (ids.isEmpty()) {
            return List.of();
        }
        KnowledgeDocument document = knowledge.document(tenantId, documentId, false, null);
        if (document == null || document.getSubmitterId() == null) {
            return List.of();
        }
        List<OaRemoteModels.UserOptionVO> uploaders =
                remoteReferenceService.listUsersByIds(tenantId, List.of(document.getSubmitterId()), true);
        if (uploaders.isEmpty() || !StringUtils.hasText(uploaders.get(0).getUserName())) {
            return List.of();
        }
        String uploaderUserName = uploaders.get(0).getUserName();
        OaRemoteModels.FileBizQueryReq req = new OaRemoteModels.FileBizQueryReq();
        req.setTenantId(tenantId);
        req.setFileIds(ids);
        req.setCreateBy(uploaderUserName);
        req.setRequirePrivate(true);
        R<List<OaRemoteModels.FileDetailVO>> res = authReferenceClient.listFilesByBiz(req);
        if (res == null || !res.isSuccess() || res.getData() == null) {
            return List.of();
        }
        return res.getData().stream()
                .filter(file -> Objects.equals(uploaderUserName, file.getCreateBy()))
                .filter(file -> !StringUtils.hasText(file.getBizType()))
                .filter(file -> file.getFileType() != null && file.getFileType().matches("^[a-z0-9]{1,10}$"))
                .filter(file -> file.getFileSize() != null && file.getFileSize() > 0L)
                .sorted(Comparator.comparing(OaRemoteModels.FileDetailVO::getFileId))
                .map(file -> {
                    PortalKnowledgeVO.Attachment item = new PortalKnowledgeVO.Attachment();
                    item.setFileId(file.getFileId());
                    item.setFileName(file.getFileName());
                    item.setFileSize(file.getFileSize());
                    return item;
                })
                .toList();
    }

    public List<PortalKnowledgeVO.Attachment> selected(Long tenantId, Long documentId, String references, List<Long> selected) {
        List<Long> ids = KnowledgeAttachmentRules.validate(selected);
        if (ids.isEmpty()) return List.of();
        List<PortalKnowledgeVO.Attachment> result = candidates(tenantId, documentId, references).stream()
                .filter(file -> ids.contains(file.getFileId())).toList();
        if (result.size() != ids.size()) throw new ServiceException("所选附件不存在、未属于指定版本或不允许对外发布，请核对最新状态", 409);
        return result;
    }
}
