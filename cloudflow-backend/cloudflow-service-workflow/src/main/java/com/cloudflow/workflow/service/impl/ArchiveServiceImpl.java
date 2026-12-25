package com.cloudflow.workflow.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.workflow.domain.WfProcessArchive;
import com.cloudflow.workflow.domain.WfProcessDefinition;
import com.cloudflow.workflow.domain.dto.ArchivedWorkflowDTO;
import com.cloudflow.workflow.domain.dto.BatchOperationResultDTO;
import com.cloudflow.workflow.domain.dto.OperationDetailDTO;
import com.cloudflow.workflow.domain.dto.SafetyCheckResultDTO;
import com.cloudflow.workflow.domain.enums.WfProcessStatus;
import com.cloudflow.workflow.enums.OperationType;
import com.cloudflow.workflow.enums.TargetType;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfDeployRecordMapper;
import com.cloudflow.workflow.mapper.WfProcessArchiveMapper;
import com.cloudflow.workflow.mapper.WfProcessDefinitionMapper;
import com.cloudflow.workflow.service.IArchiveService;
import com.cloudflow.workflow.service.IAuditLogService;
import com.cloudflow.workflow.service.INotificationService;
import com.cloudflow.workflow.service.WorkflowConfigurationLockService;
import com.cloudflow.workflow.service.WorkflowDirectoryService;
import com.cloudflow.workflow.util.SafetyChecker;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

/**
 * 流程归档服务实现（100% SQL 位于 XML，目录解析统一经由 WorkflowDirectoryService）。
 */
@Slf4j
@Service
public class ArchiveServiceImpl implements IArchiveService {

    @Autowired
    private WfProcessDefinitionMapper definitionMapper;

    @Autowired
    private WfProcessArchiveMapper archiveMapper;

    @Autowired
    private WfDeployRecordMapper deployRecordMapper;

    @Autowired
    private WorkflowDirectoryService directoryService;

    @Autowired
    private SafetyChecker safetyChecker;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IAuditLogService auditLogService;

    @Autowired
    private INotificationService notificationService;

    @Autowired
    private WorkflowConfigurationLockService configurationLocks;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Override
    public BatchOperationResultDTO archiveWorkflow(String workflowId, String reason) {
        List<String> workflowIds = new ArrayList<>();
        workflowIds.add(workflowId);
        return archiveWorkflows(workflowIds, reason);
    }

    @Override
    public BatchOperationResultDTO archiveWorkflows(List<String> workflowIds, String reason) {
        log.info("开始批量归档流程, workflowCount={}, reason={}", workflowIds.size(), reason);

        SafetyCheckResultDTO safetyCheck = safetyChecker.checkSafety(workflowIds);
        if (!safetyCheck.getSafe()) {
            log.warn("安全检查失败: {}", safetyCheck.getMessage());
            return BatchOperationResultDTO.builder()
                    .totalCount(workflowIds.size())
                    .successCount(0)
                    .failedCount(workflowIds.size())
                    .skippedCount(0)
                    .message("安全检查失败: " + safetyCheck.getMessage())
                    .details(new ArrayList<>())
                    .build();
        }

        List<OperationDetailDTO> details = new ArrayList<>();
        for (String workflowId : workflowIds) {
            OperationDetailDTO detail = executeWorkflowOperation(workflowId, () -> archiveSingleWorkflow(workflowId, reason));
            details.add(detail);
        }

        long successCount = details.stream().filter(d -> "success".equals(d.getStatus())).count();
        long failedCount = details.stream().filter(d -> "failed".equals(d.getStatus())).count();
        long skippedCount = details.stream().filter(d -> "skipped".equals(d.getStatus())).count();

        BatchOperationResultDTO result = BatchOperationResultDTO.builder()
                .totalCount(workflowIds.size())
                .successCount((int) successCount)
                .failedCount((int) failedCount)
                .skippedCount((int) skippedCount)
                .message(String.format("归档完成: 成功 %d, 失败 %d, 跳过 %d", successCount, failedCount, skippedCount))
                .details(details)
                .build();

        log.info("批量归档完成: {}", result.getMessage());
        return result;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public OperationDetailDTO archiveSingleWorkflow(String workflowId, String reason) {
        try {
            WfProcessDefinition definition = configurationLocks.lockDefinition(workflowId).requireDefinition(workflowId);
            ensureWorkflowTenantAccess(definition, "归档流程");

            if (definition.getIsArchived() != null && definition.getIsArchived() == 1) {
                return OperationDetailDTO.builder()
                        .workflowId(workflowId)
                        .workflowName(definition.getProcessName())
                        .status("skipped")
                        .message("流程已归档")
                        .build();
            }
            if (configurationLocks.countDefinitionInstances(definition, WfProcessStatus.openCodes()) > 0) {
                throw WorkflowException.invalidState("流程存在运行中或暂停中的实例，无法归档");
            }

            WfProcessArchive archive = new WfProcessArchive();
            archive.setId(UUID.randomUUID().toString().replace("-", ""));
            archive.setWorkflowId(workflowId);
            archive.setWorkflowName(definition.getProcessName());
            archive.setArchivedBy(String.valueOf(UserContext.getUserId()));
            archive.setArchivedAt(LocalDateTime.now());
            archive.setArchiveReason(reason);
            archive.setCanRestore(1);

            try {
                archive.setOriginalData(objectMapper.writeValueAsString(definition));
            } catch (JsonProcessingException failure) {
                throw new WorkflowException("序列化流程归档数据失败", failure);
            }

            if (archiveMapper.insert(archive) != 1) {
                throw WorkflowException.invalidState("流程归档记录创建失败");
            }

            definition.setIsArchived(1);
            if (definitionMapper.updateById(definition) != 1) {
                throw WorkflowException.invalidState("流程归档失败，请刷新后重试");
            }

            String operatorName = StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "管理员";
            Long createById = parseUserId(definition.getCreateBy());
            if (createById != null) {
                notificationService.sendArchiveNotification(
                        createById, workflowId, definition.getProcessName(), reason, operatorName);
            }

            auditLogService.log(OperationType.WORKFLOW_ARCHIVE, TargetType.WORKFLOW,
                    workflowId, definition.getProcessName(), reason);

            return OperationDetailDTO.builder()
                    .workflowId(workflowId)
                    .workflowName(definition.getProcessName())
                    .status("success")
                    .message("归档成功")
                    .build();
        } catch (WorkflowException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new WorkflowException("归档流程失败", failure);
        }
    }

    @Override
    public BatchOperationResultDTO restoreWorkflow(String workflowId) {
        List<String> workflowIds = new ArrayList<>();
        workflowIds.add(workflowId);
        return restoreWorkflows(workflowIds);
    }

    @Override
    public BatchOperationResultDTO restoreWorkflows(List<String> workflowIds) {
        log.info("开始批量恢复归档流程, workflowCount={}", workflowIds.size());
        List<OperationDetailDTO> details = new ArrayList<>();
        for (String workflowId : workflowIds) {
            details.add(executeWorkflowOperation(workflowId, () -> restoreSingleWorkflow(workflowId)));
        }

        long successCount = details.stream().filter(d -> "success".equals(d.getStatus())).count();
        long failedCount = details.stream().filter(d -> "failed".equals(d.getStatus())).count();
        long skippedCount = details.stream().filter(d -> "skipped".equals(d.getStatus())).count();

        return BatchOperationResultDTO.builder()
                .totalCount(workflowIds.size())
                .successCount((int) successCount)
                .failedCount((int) failedCount)
                .skippedCount((int) skippedCount)
                .message(String.format("恢复完成: 成功 %d, 失败 %d, 跳过 %d", successCount, failedCount, skippedCount))
                .details(details)
                .build();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public OperationDetailDTO restoreSingleWorkflow(String workflowId) {
        try {
            WfProcessDefinition definition = configurationLocks.lockDefinition(workflowId).requireDefinition(workflowId);
            ensureWorkflowTenantAccess(definition, "恢复归档流程");

            if (definition.getIsArchived() == null || definition.getIsArchived() == 0) {
                return OperationDetailDTO.builder()
                        .workflowId(workflowId)
                        .workflowName(definition.getProcessName())
                        .status("skipped")
                        .message("流程未归档")
                        .build();
            }

            definition.setIsArchived(0);
            if (definitionMapper.updateById(definition) != 1) {
                throw WorkflowException.invalidState("流程恢复失败，请刷新后重试");
            }

            String operatorName = StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "管理员";
            Long createById = parseUserId(definition.getCreateBy());
            if (createById != null) {
                notificationService.sendRestoreNotification(createById, workflowId, definition.getProcessName(), operatorName);
            }

            auditLogService.log(OperationType.WORKFLOW_RESTORE, TargetType.WORKFLOW,
                    workflowId, definition.getProcessName(), "恢复归档流程");

            return OperationDetailDTO.builder()
                    .workflowId(workflowId)
                    .workflowName(definition.getProcessName())
                    .status("success")
                    .message("恢复成功")
                    .build();
        } catch (WorkflowException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new WorkflowException("恢复流程失败", failure);
        }
    }

    @Override
    public Page<ArchivedWorkflowDTO> listArchivedWorkflows(String keyword,
                                                           LocalDateTime archivedAfter,
                                                           LocalDateTime archivedBefore,
                                                           int pageNum,
                                                           int pageSize) {
        Long currentTenantId = UserContext.getTenantId();
        Page<WfProcessArchive> archivePage = archiveMapper.selectArchivedPage(
                new Page<>(pageNum, pageSize), currentTenantId, keyword, archivedAfter, archivedBefore);

        Page<ArchivedWorkflowDTO> resultPage = new Page<>(pageNum, pageSize);
        resultPage.setTotal(archivePage.getTotal());

        Map<String, String> archivedByNameMap = resolveUserNameMap(
                archivePage.getRecords().stream().map(WfProcessArchive::getArchivedBy).collect(Collectors.toList()));
        List<ArchivedWorkflowDTO> dtoList = archivePage.getRecords().stream()
                .map(archive -> convertToDTO(archive, archivedByNameMap))
                .collect(Collectors.toList());
        resultPage.setRecords(dtoList);
        return resultPage;
    }

    @Override
    @Audit(name = "永久删除流程", highRisk = true)
    public BatchOperationResultDTO permanentDeleteWorkflow(String workflowId) {
        List<String> workflowIds = new ArrayList<>();
        workflowIds.add(workflowId);
        return permanentDeleteWorkflows(workflowIds);
    }

    @Override
    @Audit(name = "批量永久删除流程", highRisk = true)
    public BatchOperationResultDTO permanentDeleteWorkflows(List<String> workflowIds) {
        List<OperationDetailDTO> details = new ArrayList<>();
        for (String workflowId : workflowIds) {
            details.add(executeWorkflowOperation(workflowId, () -> permanentDeleteSingleWorkflow(workflowId)));
        }

        long successCount = details.stream().filter(d -> "success".equals(d.getStatus())).count();
        long failedCount = details.stream().filter(d -> "failed".equals(d.getStatus())).count();
        long skippedCount = details.stream().filter(d -> "skipped".equals(d.getStatus())).count();

        return BatchOperationResultDTO.builder()
                .totalCount(workflowIds.size())
                .successCount((int) successCount)
                .failedCount((int) failedCount)
                .skippedCount((int) skippedCount)
                .message(String.format("永久删除完成: 成功 %d, 失败 %d, 跳过 %d", successCount, failedCount, skippedCount))
                .details(details)
                .build();
    }

    @Audit(name = "永久删除单个流程", highRisk = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public OperationDetailDTO permanentDeleteSingleWorkflow(String workflowId) {
        try {
            WfProcessDefinition definition = configurationLocks.lockDefinition(workflowId).requireDefinition(workflowId);
            ensureWorkflowTenantAccess(definition, "永久删除流程");
            if (configurationLocks.countDefinitionInstances(definition, WfProcessStatus.openCodes()) > 0) {
                throw WorkflowException.invalidState("流程存在运行中或暂停中的实例，无法永久删除");
            }

            String workflowName = definition.getProcessName();

            deployRecordMapper.deleteByProcessDefId(workflowId);
            archiveMapper.deleteByWorkflowId(workflowId);

            if (definitionMapper.deletePhysicalById(workflowId) != 1) {
                throw WorkflowException.invalidState("流程永久删除失败，请刷新后重试");
            }

            auditLogService.log(OperationType.WORKFLOW_DELETE, TargetType.WORKFLOW,
                    workflowId, workflowName, "永久删除流程");

            return OperationDetailDTO.builder()
                    .workflowId(workflowId)
                    .workflowName(workflowName)
                    .status("success")
                    .message("永久删除成功")
                    .build();
        } catch (WorkflowException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new WorkflowException("永久删除流程失败", failure);
        }
    }

    private OperationDetailDTO executeWorkflowOperation(String workflowId, Supplier<OperationDetailDTO> operation) {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        try {
            return transaction.execute(status -> operation.get());
        } catch (Exception failure) {
            log.error("流程配置操作已回滚: workflowId={}", workflowId, failure);
            return OperationDetailDTO.builder()
                    .workflowId(workflowId)
                    .workflowName("未知")
                    .status("failed")
                    .message(failure.getMessage())
                    .build();
        }
    }

    private ArchivedWorkflowDTO convertToDTO(WfProcessArchive archive, Map<String, String> userNameMap) {
        return ArchivedWorkflowDTO.builder()
                .id(archive.getId())
                .workflowId(archive.getWorkflowId())
                .workflowName(archive.getWorkflowName())
                .archivedBy(archive.getArchivedBy())
                .archivedByName(resolveUserDisplayName(archive.getArchivedBy(), userNameMap))
                .archivedAt(archive.getArchivedAt())
                .archiveReason(archive.getArchiveReason())
                .canRestore(archive.getCanRestore() != null && archive.getCanRestore() == 1)
                .build();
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

    private void ensureWorkflowTenantAccess(WfProcessDefinition definition, String operation) {
        Long currentTenantId = UserContext.getTenantId();
        if (currentTenantId != null && !Objects.equals(currentTenantId, definition.getTenantId())) {
            throw WorkflowException.permissionDenied(operation);
        }
    }
}
