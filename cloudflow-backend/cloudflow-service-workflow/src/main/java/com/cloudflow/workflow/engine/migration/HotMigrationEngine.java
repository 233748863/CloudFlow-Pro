package com.cloudflow.workflow.engine.migration;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.HotMigrateAnalyzeReq;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.HotMigrateExecuteReq;
import com.cloudflow.workflow.domain.entity.WfDefinitionVersion;
import com.cloudflow.workflow.domain.entity.WfHotMigrationLog;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.HotMigrateAnalyzeVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.HotMigrationLogVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.MigratableInstanceVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.TargetNodeOptionVO;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.core.ExecutionEngine;
import com.cloudflow.workflow.engine.core.GraphCompiler;
import com.cloudflow.workflow.engine.core.GraphCompiler.CompiledGraph;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.lock.InstanceLockManager;
import com.cloudflow.workflow.mapper.WfDefinitionVersionMapper;
import com.cloudflow.workflow.mapper.WfHotMigrationLogMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.integration.WorkflowAuditService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 运行中实例热迁移分析与执行引擎（支持 COMPATIBLE / FORCE_REMAP / RESTART 三种模式）。
 */
@Component
@RequiredArgsConstructor
public class HotMigrationEngine {

    private final WfDefinitionVersionMapper versionMapper;
    private final WfInstanceMapper instanceMapper;
    private final WfTaskMapper taskMapper;
    private final WfHotMigrationLogMapper migrationLogMapper;
    private final GraphCompiler graphCompiler;
    private final ExecutionEngine executionEngine;
    private final InstanceLockManager lockManager;
    private final WorkflowAuditService auditService;
    private final ObjectMapper objectMapper;

    public HotMigrateAnalyzeVO analyze(Long tenantId, String definitionId, HotMigrateAnalyzeReq req) {
        WfDefinitionVersion fromVer = requireVersion(tenantId, definitionId, req.getFromVersionNo());
        WfDefinitionVersion toVer = requireVersion(tenantId, definitionId, req.getToVersionNo());
        CompiledGraph targetGraph = graphCompiler.compile(toVer.getGraphJson());
        List<WfInstance> running = instanceMapper.selectRunningByDefVersion(tenantId, definitionId, fromVer.getVersionId());

        HotMigrateAnalyzeVO vo = new HotMigrateAnalyzeVO();
        vo.setFromVersionNo(fromVer.getVersionNo());
        vo.setToVersionNo(toVer.getVersionNo());
        vo.setTotalRunning(running.size());

        Set<String> missingKeys = new LinkedHashSet<>();
        int compatibleCount = 0;
        for (NodeDef node : targetGraph.getNodeMap().values()) {
            NodeType type = NodeType.parse(node.getType());
            if (type == NodeType.APPROVAL || type == NodeType.HANDLING) {
                TargetNodeOptionVO opt = new TargetNodeOptionVO();
                opt.setNodeKey(node.getId());
                opt.setNodeName(node.getTitle());
                opt.setNodeType(type.name());
                vo.getTargetNodes().add(opt);
            }
        }

        for (WfInstance inst : running) {
            List<String> currKeys = splitKeys(inst.getCurrentNodeKeys());
            List<String> missing = new ArrayList<>();
            for (String key : currKeys) {
                if (targetGraph.node(key) == null) {
                    missing.add(key);
                    missingKeys.add(key);
                }
            }
            MigratableInstanceVO item = new MigratableInstanceVO();
            item.setInstanceId(inst.getInstanceId());
            item.setProcessNo(inst.getProcessNo());
            item.setTitle(inst.getTitle());
            item.setCurrentNodeKeys(inst.getCurrentNodeKeys());
            item.setCurrentNodeNames(inst.getCurrentNodeNames());
            item.setCompatible(missing.isEmpty());
            item.setReason(missing.isEmpty() ? "节点完全兼容，可平滑迁移" : "当前节点在新版本中已删除: " + String.join(",", missing));
            if (missing.isEmpty()) {
                compatibleCount++;
            }
            vo.getInstances().add(item);
        }
        vo.setCompatibleCount(compatibleCount);
        vo.setNeedRemapCount(running.size() - compatibleCount);
        vo.setMissingNodeKeys(new ArrayList<>(missingKeys));
        return vo;
    }

    public HotMigrationLogVO execute(Long tenantId, String definitionId, HotMigrateExecuteReq req) {
        WfDefinitionVersion fromVer = requireVersion(tenantId, definitionId, req.getFromVersionNo());
        WfDefinitionVersion toVer = requireVersion(tenantId, definitionId, req.getToVersionNo());
        CompiledGraph targetGraph = graphCompiler.compile(toVer.getGraphJson());
        List<WfInstance> running = instanceMapper.selectRunningByDefVersion(tenantId, definitionId, fromVer.getVersionId());
        Set<String> targetScope = (req.getInstanceIds() != null && !req.getInstanceIds().isEmpty())
                ? new LinkedHashSet<>(req.getInstanceIds()) : null;

        int migrated = 0;
        int skipped = 0;
        int failed = 0;
        List<Map<String, Object>> details = new ArrayList<>();

        for (WfInstance inst : running) {
            if (targetScope != null && !targetScope.contains(inst.getInstanceId())) {
                continue;
            }
            Map<String, Object> itemResult = new LinkedHashMap<>();
            itemResult.put("instanceId", inst.getInstanceId());
            try {
                boolean done = lockManager.executeWithLock(inst.getInstanceId(), () -> migrateSingle(
                        inst.getTenantId(), inst.getInstanceId(), toVer, targetGraph, req));
                if (done) {
                    migrated++;
                    itemResult.put("status", "MIGRATED");
                } else {
                    skipped++;
                    itemResult.put("status", "SKIPPED");
                }
            } catch (Exception ex) {
                failed++;
                itemResult.put("status", "FAILED");
                itemResult.put("error", ex.getMessage());
            }
            details.add(itemResult);
        }

        WfHotMigrationLog logEntity = new WfHotMigrationLog();
        logEntity.setTenantId(tenantId);
        logEntity.setDefinitionId(definitionId);
        logEntity.setProcessKey(toVer.getProcessKey());
        logEntity.setFromVersionNo(fromVer.getVersionNo());
        logEntity.setToVersionNo(toVer.getVersionNo());
        logEntity.setMigrationMode(req.getMigrationMode() != null ? req.getMigrationMode() : "COMPATIBLE");
        logEntity.setTotalCount(migrated + skipped + failed);
        logEntity.setMigratedCount(migrated);
        logEntity.setSkippedCount(skipped);
        logEntity.setFailedCount(failed);
        logEntity.setExecutedBy(UserContext.getUserId());
        logEntity.setExecutedByName(UserContext.getUserName());
        logEntity.setExecutedAt(LocalDateTime.now());
        try {
            logEntity.setDetailJson(objectMapper.writeValueAsString(details));
        } catch (Exception ignored) {
        }
        migrationLogMapper.insert(logEntity);
        auditService.record("HOT_MIGRATE", "DEFINITION", definitionId, toVer.getProcessKey(),
                "热迁移 v" + fromVer.getVersionNo() + " -> v" + toVer.getVersionNo(), logEntity);

        HotMigrationLogVO vo = new HotMigrationLogVO();
        vo.setId(logEntity.getId());
        vo.setDefinitionId(definitionId);
        vo.setFromVersionNo(logEntity.getFromVersionNo());
        vo.setToVersionNo(logEntity.getToVersionNo());
        vo.setMigrationMode(logEntity.getMigrationMode());
        vo.setTotalCount(logEntity.getTotalCount());
        vo.setMigratedCount(migrated);
        vo.setSkippedCount(skipped);
        vo.setFailedCount(failed);
        vo.setExecutedByName(logEntity.getExecutedByName());
        vo.setExecutedAt(logEntity.getExecutedAt());
        return vo;
    }

    private boolean migrateSingle(Long tenantId, String instanceId, WfDefinitionVersion toVer,
                                  CompiledGraph targetGraph, HotMigrateExecuteReq req) {
        WfInstance inst = instanceMapper.selectByTenantAndId(tenantId, instanceId);
        if (inst == null || !"RUNNING".equals(inst.getStatus())) {
            return false;
        }
        String mode = req.getMigrationMode() != null ? req.getMigrationMode() : "COMPATIBLE";
        List<String> currKeys = splitKeys(inst.getCurrentNodeKeys());
        boolean allPresent = currKeys.stream().allMatch(k -> targetGraph.node(k) != null);

        if ("COMPATIBLE".equalsIgnoreCase(mode)) {
            if (!allPresent) {
                return false;
            }
            inst.setDefinitionVersionId(toVer.getVersionId());
            inst.setFormId(toVer.getFormId());
            inst.setFormVersionNo(toVer.getFormVersionNo());
            instanceMapper.updateById(inst);
            return true;
        }

        if ("FORCE_REMAP".equalsIgnoreCase(mode)) {
            inst.setDefinitionVersionId(toVer.getVersionId());
            inst.setFormId(toVer.getFormId());
            inst.setFormVersionNo(toVer.getFormVersionNo());
            List<WfTask> todos = taskMapper.selectByInstanceAndStatus(tenantId, instanceId, "TODO");
            for (WfTask task : todos) {
                if (targetGraph.node(task.getNodeKey()) == null) {
                    String mappedKey = req.getNodeMapping() != null ? req.getNodeMapping().get(task.getNodeKey()) : null;
                    if (mappedKey == null || targetGraph.node(mappedKey) == null) {
                        throw WorkflowException.validationError("未指定失效节点 " + task.getNodeKey() + " 的目标映射");
                    }
                    NodeDef targetNode = targetGraph.node(mappedKey);
                    task.setNodeKey(targetNode.getId());
                    task.setNodeName(targetNode.getTitle());
                    taskMapper.updateById(task);
                }
            }
            instanceMapper.updateById(inst);
            return true;
        }

        if ("RESTART".equalsIgnoreCase(mode)) {
            taskMapper.cancelAllTodoByInstance(tenantId, instanceId, LocalDateTime.now());
            inst.setDefinitionVersionId(toVer.getVersionId());
            inst.setFormId(toVer.getFormId());
            inst.setFormVersionNo(toVer.getFormVersionNo());
            instanceMapper.updateById(inst);
            ExecutionContext ctx = executionEngine.buildContext(inst, UserContext.getUserId(), UserContext.getUserName(), "热迁移重启至新版本");
            if (targetGraph.getStartNode() != null) {
                executionEngine.enterNode(ctx, targetGraph.getStartNode().getId(), "hot_migrate_restart");
            }
            return true;
        }
        return false;
    }

    private WfDefinitionVersion requireVersion(Long tenantId, String definitionId, Integer versionNo) {
        WfDefinitionVersion ver = versionMapper.selectByDefAndVersionNo(tenantId, definitionId, versionNo);
        if (ver == null) {
            throw WorkflowException.notFound("流程版本不存在: v" + versionNo);
        }
        return ver;
    }

    private List<String> splitKeys(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        List<String> list = new ArrayList<>();
        for (String s : csv.split(",")) {
            if (!s.isBlank()) {
                list.add(s.trim());
            }
        }
        return list;
    }
}
