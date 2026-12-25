package com.cloudflow.workflow.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.workflow.domain.WfProcessDefinition;
import com.cloudflow.workflow.domain.WorkflowVersion;
import com.cloudflow.workflow.domain.dto.VersionDTO;
import com.cloudflow.workflow.domain.dto.VersionDetailDTO;
import com.cloudflow.workflow.domain.enums.WfProcessStatus;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfProcessDefinitionMapper;
import com.cloudflow.workflow.mapper.WfProcessInstanceMapper;
import com.cloudflow.workflow.service.INotificationService;
import com.cloudflow.workflow.service.IVersionService;
import com.cloudflow.workflow.service.WorkflowConfigurationLockService;
import com.cloudflow.workflow.service.WorkflowConfigurationLockService.LockedConfiguration;
import com.cloudflow.workflow.service.WorkflowDirectoryService;
import com.cloudflow.workflow.service.WorkflowTriggerSecrets;
import com.cloudflow.workflow.util.VersionNumberGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 流程版本服务实现（唯一版本事实源为 wf_process_definition 多版本行；100% XML SQL + WorkflowDirectoryService）。
 */
@Slf4j
@Service
public class VersionServiceImpl implements IVersionService {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WfProcessDefinitionMapper definitionMapper;

    @Autowired
    private WfProcessInstanceMapper instanceMapper;

    @Autowired
    private INotificationService notificationService;

    @Autowired
    private WorkflowDirectoryService directoryService;

    @Autowired
    private WorkflowTriggerSecrets triggerSecrets;

    @Autowired
    private WorkflowConfigurationLockService configurationLocks;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WorkflowVersion createVersion(String workflowId, String definition, String changeLog, String createdBy) {
        LockedConfiguration locked = configurationLocks.lockDefinition(workflowId);
        WfProcessDefinition row = locked.requireDefinition(workflowId);
        WfProcessDefinition previous = findPreviousVersionRow(locked, row);

        String newVersionNumber;
        VersionNumberGenerator.ChangeType changeType;
        if (previous == null || !StringUtils.hasText(previous.getModelJson())) {
            newVersionNumber = "1.0.0";
            changeType = VersionNumberGenerator.ChangeType.MAJOR;
        } else {
            changeType = VersionNumberGenerator.detectChangeType(previous.getModelJson(), definition);
            String baseNumber = StringUtils.hasText(previous.getCurrentVersion())
                    ? previous.getCurrentVersion() : "1.0.0";
            newVersionNumber = VersionNumberGenerator.generateNextVersion(baseNumber, changeType);
        }

        row.setCurrentVersion(newVersionNumber);
        row.setChangeLog(changeLog != null ? changeLog : "自动保存");
        row.setChangeType(changeType.getValue());
        row.setChecksum(calculateChecksum(definition));
        row.setUpdateTime(LocalDateTime.now());
        if (StringUtils.hasText(createdBy)) {
            row.setUpdateBy(createdBy);
        }
        if (definitionMapper.updateById(row) != 1) {
            throw new WorkflowException("填充版本元数据失败, definitionId=" + workflowId);
        }
        return toVersionVO(row);
    }

    @Override
    public List<VersionDTO> getVersionHistory(String workflowId) {
        WfProcessDefinition row = requireWorkflowAndTenantAccess(workflowId, "查询流程版本历史");
        List<WfProcessDefinition> rows = definitionMapper.selectVersionsByKey(row.getTenantId(), row.getProcessKey());

        Map<String, String> creatorNameMap = resolveUserNameMap(rows.stream()
                .map(r -> StringUtils.hasText(r.getUpdateBy()) ? r.getUpdateBy() : r.getCreateBy())
                .collect(Collectors.toList()));

        return rows.stream()
                .map(r -> convertToDTO(toVersionVO(r), creatorNameMap))
                .collect(Collectors.toList());
    }

    @Override
    public VersionDetailDTO getVersionDetail(String versionId) {
        WfProcessDefinition row = requireWorkflowAndTenantAccess(versionId, "查询版本详情");
        WorkflowVersion vo = toVersionVO(row);
        return convertToDetailDTO(vo, resolveUserName(vo.getCreatedBy()));
    }

    @Override
    public WorkflowVersion getLatestVersion(String workflowId) {
        WfProcessDefinition row = requireWorkflowAndTenantAccess(workflowId, "查询最新版本");
        WfProcessDefinition latest = definitionMapper.selectLatestVersionByKey(row.getTenantId(), row.getProcessKey());
        return latest != null ? toVersionVO(latest) : null;
    }

    @Override
    public WorkflowVersion getVersionByNumber(String workflowId, String versionNumber) {
        WfProcessDefinition row = requireWorkflowAndTenantAccess(workflowId, "按版本号查询版本");
        WfProcessDefinition matched = definitionMapper.selectVersionBySemanticNumber(
                row.getTenantId(), row.getProcessKey(), versionNumber);
        return matched != null ? toVersionVO(matched) : null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WorkflowVersion rollbackToVersion(String workflowId, String targetVersionId, String reason,
                                             Boolean forceRollback, String operatorId) {
        LockedConfiguration locked = configurationLocks.lockDefinition(workflowId);
        WfProcessDefinition current = locked.requireDefinition(workflowId);
        WfProcessDefinition target = locked.requireDefinition(targetVersionId);
        if (!Objects.equals(current.getProcessKey(), target.getProcessKey())) {
            throw new WorkflowException("版本不属于该流程");
        }
        if (targetVersionId.equals(workflowId)) {
            throw new WorkflowException("目标版本与当前版本相同，无需回滚");
        }
        if (!StringUtils.hasText(target.getModelJson())) {
            throw new WorkflowException("目标版本缺少流程模型，无法回滚");
        }
        locked.requireBoundForm(target.getFormId());

        if (!Boolean.TRUE.equals(forceRollback)
                && configurationLocks.countProcessInstances(current, WfProcessStatus.openCodes()) > 0) {
            throw new WorkflowException("该流程有正在运行的实例，请先处理或使用强制回滚");
        }

        WfProcessDefinition latest = locked.latest(current.getProcessKey());
        if (latest == null) {
            throw new WorkflowException("流程没有当前版本");
        }

        String baseNumber = StringUtils.hasText(latest.getCurrentVersion()) ? latest.getCurrentVersion() : "1.0.0";
        String newVersionNumber = VersionNumberGenerator.generateNextVersion(
                baseNumber, VersionNumberGenerator.ChangeType.MAJOR);
        LocalDateTime now = LocalDateTime.now();

        latest.setIsLatest(0);
        if (definitionMapper.updateById(latest) != 1) {
            throw WorkflowException.invalidState("流程版本指针更新失败，请刷新后重试");
        }

        for (WfProcessDefinition previous : locked.versions(current.getProcessKey())) {
            if ("PUBLISHED".equals(previous.getStatus())) {
                previous.setStatus("ARCHIVED");
                if (definitionMapper.updateById(previous) != 1) {
                    throw WorkflowException.invalidState("旧流程版本归档失败，请刷新后重试");
                }
            }
        }

        WfProcessDefinition rollbackRow = new WfProcessDefinition();
        BeanUtils.copyProperties(target, rollbackRow);
        rollbackRow.setDefinitionId(UUID.randomUUID().toString());
        rollbackRow.setVersion((latest.getVersion() != null ? latest.getVersion() : 0) + 1);
        rollbackRow.setVersionLock(0);
        rollbackRow.setIsLatest(1);
        rollbackRow.setStatus("PUBLISHED");
        rollbackRow.setCurrentVersion(newVersionNumber);
        rollbackRow.setChangeLog("回滚自版本 " + target.getCurrentVersion()
                + (reason != null ? "，原因：" + reason : ""));
        rollbackRow.setChangeType(VersionNumberGenerator.ChangeType.MAJOR.getValue());
        rollbackRow.setChecksum(calculateChecksum(target.getModelJson()));
        rollbackRow.setIsRollback(1);
        rollbackRow.setRollbackFromVersion(target.getCurrentVersion());
        rollbackRow.setCreateTime(now);
        rollbackRow.setUpdateTime(now);
        if (StringUtils.hasText(operatorId)) {
            rollbackRow.setCreateBy(operatorId);
            rollbackRow.setUpdateBy(operatorId);
        }
        if (definitionMapper.insert(rollbackRow) != 1) {
            throw WorkflowException.invalidState("回滚流程版本创建失败");
        }

        sendRollbackNotice(current, latest, target, reason);
        return toVersionVO(rollbackRow);
    }

    @Override
    public boolean hasRunningInstances(String workflowId) {
        WfProcessDefinition row = requireWorkflowAndTenantAccess(workflowId, "查询运行中实例");
        long count = instanceMapper.countByDefKeyAndStatuses(
                row.getTenantId(), row.getProcessKey(), WfProcessStatus.openCodes());
        return count > 0;
    }

    private WfProcessDefinition findPreviousVersionRow(LockedConfiguration locked, WfProcessDefinition row) {
        if (row.getVersion() == null) {
            return null;
        }
        return locked.versions(row.getProcessKey()).stream()
                .filter(previous -> previous.getVersion() != null && previous.getVersion() < row.getVersion())
                .max(Comparator.comparingInt(WfProcessDefinition::getVersion)).orElse(null);
    }

    private WorkflowVersion toVersionVO(WfProcessDefinition row) {
        WorkflowVersion vo = new WorkflowVersion();
        vo.setId(row.getDefinitionId());
        vo.setWorkflowId(row.getDefinitionId());
        vo.setVersionNumber(StringUtils.hasText(row.getCurrentVersion()) ? row.getCurrentVersion() : "1.0.0");
        vo.setDefinition(triggerSecrets.maskModel(row.getModelJson()));
        vo.setChangeLog(row.getChangeLog());
        vo.setChangeType(row.getChangeType());
        vo.setCreatedBy(StringUtils.hasText(row.getUpdateBy()) ? row.getUpdateBy() : row.getCreateBy());
        vo.setCreatedAt(row.getUpdateTime() != null ? row.getUpdateTime() : row.getCreateTime());
        vo.setIsRollback(row.getIsRollback() != null ? row.getIsRollback() : 0);
        vo.setRollbackFromVersion(row.getRollbackFromVersion());
        vo.setChecksum(row.getChecksum());
        vo.setTenantId(row.getTenantId());
        return vo;
    }

    private void sendRollbackNotice(WfProcessDefinition current, WfProcessDefinition latest,
                                    WfProcessDefinition target, String reason) {
        try {
            Long createById = parseUserId(current.getCreateBy());
            if (createById == null) {
                return;
            }
            String operatorName = StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "管理员";
            notificationService.sendRollbackNotification(
                    createById, current.getDefinitionId(), current.getProcessName(),
                    latest.getCurrentVersion(), target.getCurrentVersion(),
                    reason != null ? reason : "版本回滚", operatorName);
        } catch (Exception e) {
            log.warn("发送回滚通知失败: {}", e.getMessage());
        }
    }

    private String calculateChecksum(String definition) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(definition.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            log.error("计算校验和失败", e);
            return "";
        }
    }

    private VersionDTO convertToDTO(WorkflowVersion version, Map<String, String> userNameMap) {
        VersionDTO dto = new VersionDTO();
        BeanUtils.copyProperties(version, dto);
        dto.setIsRollback(version.getIsRollback() != null && version.getIsRollback() == 1);
        dto.setCreatedByName(resolveUserDisplayName(version.getCreatedBy(), userNameMap));
        return dto;
    }

    private VersionDetailDTO convertToDetailDTO(WorkflowVersion version, String createdByName) {
        VersionDetailDTO dto = new VersionDetailDTO();
        BeanUtils.copyProperties(version, dto);
        dto.setIsRollback(version.getIsRollback() != null && version.getIsRollback() == 1);
        try {
            dto.setDefinition(objectMapper.readValue(version.getDefinition(), Object.class));
        } catch (Exception e) {
            log.error("解析流程定义失败", e);
            dto.setDefinition(version.getDefinition());
        }
        dto.setCreatedByName(createdByName);
        return dto;
    }

    private WfProcessDefinition requireWorkflowAndTenantAccess(String workflowId, String operation) {
        WfProcessDefinition definition = definitionMapper.selectById(workflowId);
        if (definition == null) {
            throw WorkflowException.processNotFound(workflowId);
        }
        Long currentTenantId = UserContext.getTenantId();
        if (currentTenantId != null && !Objects.equals(currentTenantId, definition.getTenantId())) {
            throw WorkflowException.permissionDenied(operation);
        }
        return definition;
    }

    private Map<String, String> resolveUserNameMap(List<String> rawUserIds) {
        Map<String, String> result = new HashMap<>();
        List<Long> userIds = rawUserIds.stream()
                .filter(StringUtils::hasText)
                .map(this::parseUserId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (userIds.isEmpty()) {
            return result;
        }
        Map<Long, String> resolved = directoryService.resolveUserDisplayNames(UserContext.getTenantId(), userIds);
        for (Map.Entry<Long, String> entry : resolved.entrySet()) {
            result.put(String.valueOf(entry.getKey()), entry.getValue());
        }
        return result;
    }

    private String resolveUserName(String rawUserId) {
        if (!StringUtils.hasText(rawUserId)) {
            return rawUserId;
        }
        Long userId = parseUserId(rawUserId);
        if (userId == null) {
            return rawUserId;
        }
        String displayName = directoryService.resolveUserDisplayName(UserContext.getTenantId(), userId);
        return StringUtils.hasText(displayName) ? displayName : rawUserId;
    }

    private String resolveUserDisplayName(String rawUserId, Map<String, String> userNameMap) {
        if (!StringUtils.hasText(rawUserId)) {
            return rawUserId;
        }
        return userNameMap.getOrDefault(rawUserId, rawUserId);
    }

    private Long parseUserId(String rawUserId) {
        try {
            return StringUtils.hasText(rawUserId) ? Long.valueOf(rawUserId) : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
