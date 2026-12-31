package com.cloudflow.workflow.service.launch;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.workflow.config.WorkflowProperties;
import com.cloudflow.workflow.domain.dto.launch.LaunchDtos.DraftSaveReq;
import com.cloudflow.workflow.domain.entity.WfDefinition;
import com.cloudflow.workflow.domain.entity.WfDefinitionVersion;
import com.cloudflow.workflow.domain.entity.WfLaunchDraft;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.DraftDetailVO;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfDefinitionMapper;
import com.cloudflow.workflow.mapper.WfDefinitionVersionMapper;
import com.cloudflow.workflow.mapper.WfLaunchDraftMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 发起草稿自动保存与续填服务（30天自动过期清理）。
 */
@Service
@RequiredArgsConstructor
public class LaunchDraftService {

    private final WfLaunchDraftMapper draftMapper;
    private final WfDefinitionMapper definitionMapper;
    private final WfDefinitionVersionMapper versionMapper;
    private final WorkflowProperties properties;
    private final ObjectMapper objectMapper;

    @Transactional(rollbackFor = Exception.class)
    public DraftDetailVO saveDraft(Long tenantId, Long userId, DraftSaveReq req) {
        if (req == null || req.getDefinitionId() == null || req.getDefinitionId().isBlank()) {
            throw WorkflowException.validationError("流程定义 ID 不能为空");
        }
        WfDefinition def = definitionMapper.selectByTenantAndId(tenantId, req.getDefinitionId());
        if (def == null || def.getActiveVersionId() == null) {
            throw WorkflowException.notFound("流程未发布或不存在");
        }
        WfDefinitionVersion ver = versionMapper.selectByTenantAndId(tenantId, def.getActiveVersionId());
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expireAt = now.plusDays(properties.draftExpireDays());

        WfLaunchDraft draft = draftMapper.selectByUserAndDef(tenantId, userId, def.getDefinitionId());
        boolean isNew = draft == null;
        if (isNew) {
            draft = new WfLaunchDraft();
            draft.setDraftId("dft_" + UUID.randomUUID().toString().replace("-", ""));
            draft.setTenantId(tenantId);
            draft.setDefinitionId(def.getDefinitionId());
            draft.setUserId(userId);
            draft.setCreateTime(now);
        }
        draft.setDefinitionVersionId(ver.getVersionId());
        draft.setTitle(req.getTitle() != null && !req.getTitle().isBlank() ? req.getTitle() : def.getProcessName());
        draft.setSnapshotDigest(ver.getModelDigest());
        draft.setLastSavedAt(now);
        draft.setExpireAt(expireAt);
        draft.setUpdateTime(now);
        try {
            draft.setFormDataJson(objectMapper.writeValueAsString(req.getFormData() != null ? req.getFormData() : Map.of()));
            draft.setNodeAssigneesJson(objectMapper.writeValueAsString(req.getNodeAssignees() != null ? req.getNodeAssignees() : Map.of()));
        } catch (Exception ex) {
            throw WorkflowException.validationError("草稿数据序列化失败");
        }
        if (isNew) {
            draftMapper.insert(draft);
        } else {
            draftMapper.updateById(draft);
        }
        return toDetailVO(draft);
    }

    @Audit(name = "删除流程发起草稿", spel = "#draftId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteDraft(Long tenantId, Long userId, String draftId) {
        WfLaunchDraft draft = draftMapper.selectByTenantAndId(tenantId, draftId);
        if (draft == null) {
            return;
        }
        if (!Objects.equals(draft.getUserId(), userId)) {
            throw WorkflowException.permissionDenied("无权删除他人草稿");
        }
        draftMapper.deleteById(draftId);
    }

    public DraftDetailVO getDraft(Long tenantId, Long userId, String definitionId, String draftId) {
        WfLaunchDraft draft = (draftId != null && !draftId.isBlank())
                ? draftMapper.selectByTenantAndId(tenantId, draftId)
                : draftMapper.selectByUserAndDef(tenantId, userId, definitionId);
        if (draft == null || !Objects.equals(draft.getUserId(), userId)) {
            return null;
        }
        return toDetailVO(draft);
    }

    private DraftDetailVO toDetailVO(WfLaunchDraft d) {
        DraftDetailVO vo = new DraftDetailVO();
        vo.setDraftId(d.getDraftId());
        vo.setTitle(d.getTitle());
        vo.setLastSavedAt(d.getLastSavedAt());
        try {
            if (d.getFormDataJson() != null) {
                vo.setFormData(objectMapper.readValue(d.getFormDataJson(), new TypeReference<Map<String, Object>>() {}));
            }
            if (d.getNodeAssigneesJson() != null) {
                vo.setNodeAssignees(objectMapper.readValue(d.getNodeAssigneesJson(),
                        new TypeReference<Map<String, List<Long>>>() {}));
            }
        } catch (Exception ignored) {
            vo.setFormData(new LinkedHashMap<>());
            vo.setNodeAssignees(new LinkedHashMap<>());
        }
        return vo;
    }
}
