package com.cloudflow.workflow.service.definition;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeDef;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeRegistry;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EdgeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.DefinitionQuery;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.DefinitionSaveReq;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.PackageImportReq;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.RollbackReq;
import com.cloudflow.workflow.domain.entity.WfDefinition;
import com.cloudflow.workflow.domain.entity.WfDefinitionVersion;
import com.cloudflow.workflow.domain.entity.WfHotMigrationLog;
import com.cloudflow.workflow.domain.entity.WfNodeFieldPermission;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.DefinitionItemVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.DefinitionVersionVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.DiffEntryVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.HotMigrationLogVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.PackageExportVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.PackageImportResultVO;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.VersionDiffVO;
import com.cloudflow.workflow.engine.core.GraphCompiler;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfDefinitionMapper;
import com.cloudflow.workflow.mapper.WfDefinitionVersionMapper;
import com.cloudflow.workflow.mapper.WfHotMigrationLogMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfNodeFieldPermissionMapper;
import com.cloudflow.workflow.service.integration.WorkflowAuditService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 流程定义治理、版本历史、结构化差异对比、回滚与包导入导出服务。
 */
@Service
@RequiredArgsConstructor
public class DefinitionService {

    private final WfDefinitionMapper definitionMapper;
    private final WfDefinitionVersionMapper versionMapper;
    private final WfNodeFieldPermissionMapper permissionMapper;
    private final WfInstanceMapper instanceMapper;
    private final WfHotMigrationLogMapper hotMigrationLogMapper;
    private final GraphCompiler graphCompiler;
    private final BusinessTypeRegistry businessTypeRegistry;
    private final WorkflowAuditService auditService;
    private final ObjectMapper objectMapper;

    public PageResult<DefinitionItemVO> pageDefinitions(Long tenantId, DefinitionQuery query) {
        DefinitionQuery q = query != null ? query : new DefinitionQuery();
        int pageNum = q.getPageNum() != null ? Math.max(1, q.getPageNum()) : 1;
        int pageSize = q.getPageSize() != null ? Math.min(100, Math.max(1, q.getPageSize())) : 20;
        IPage<DefinitionItemVO> page = definitionMapper.selectDefinitionPage(new Page<>(pageNum, pageSize), tenantId, q);
        for (DefinitionItemVO item : page.getRecords()) {
            if (item.getBusinessType() != null) {
                BusinessTypeDef biz = businessTypeRegistry.find(item.getBusinessType()).orElse(null);
                item.setBusinessTypeLabel(biz != null ? biz.getDisplayName() : item.getBusinessType());
            }
        }
        return PageResult.build(page);
    }

    @Transactional(rollbackFor = Exception.class)
    public DefinitionItemVO createDefinition(Long tenantId, DefinitionSaveReq req) {
        if (req == null || req.getProcessName() == null || req.getProcessName().isBlank()) {
            throw WorkflowException.validationError("流程名称不能为空");
        }
        String key = req.getProcessKey() != null && !req.getProcessKey().isBlank()
                ? req.getProcessKey().trim()
                : ("wf_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
        if (definitionMapper.selectByTenantAndKey(tenantId, key) != null) {
            throw WorkflowException.conflict("流程编码 Key 已存在: " + key);
        }
        String defId = "wfd_" + UUID.randomUUID().toString().replace("-", "");
        String verId = "wfv_" + UUID.randomUUID().toString().replace("-", "");
        WorkflowGraphDsl defaultGraph = buildStarterGraph();
        String graphJson = writeJson(defaultGraph);
        LocalDateTime now = LocalDateTime.now();
        String operator = UserContext.getUserName() != null ? UserContext.getUserName() : "admin";

        WfDefinition def = new WfDefinition();
        def.setDefinitionId(defId);
        def.setTenantId(tenantId);
        def.setProcessKey(key);
        def.setProcessName(req.getProcessName().trim());
        def.setCategoryId(req.getCategoryId());
        def.setBusinessType(req.getBusinessType());
        def.setIcon(req.getIcon() != null ? req.getIcon() : "git-branch");
        def.setDescription(req.getDescription());
        def.setTagsJson(writeJson(req.getTags() != null ? req.getTags() : List.of()));
        def.setDraftVersionId(verId);
        def.setStartPermType(req.getStartPermType() != null ? req.getStartPermType() : "ALL");
        def.setStartPermJson(writeJson(req.getStartPermTargets() != null ? req.getStartPermTargets() : List.of()));
        def.setStatus("DRAFT");
        def.setDeleted(0);
        def.setCreateBy(operator);
        def.setCreateTime(now);
        def.setUpdateBy(operator);
        def.setUpdateTime(now);
        definitionMapper.insert(def);

        WfDefinitionVersion ver = new WfDefinitionVersion();
        ver.setVersionId(verId);
        ver.setTenantId(tenantId);
        ver.setDefinitionId(defId);
        ver.setProcessKey(key);
        ver.setVersionNo(1);
        ver.setSemanticVersion("1.0.0");
        ver.setStatus("DRAFT");
        ver.setFormId(req.getFormId());
        ver.setGraphJson(graphJson);
        ver.setSettingsJson(writeJson(defaultGraph.getSettings()));
        ver.setModelDigest(graphCompiler.computeDigest(graphJson));
        ver.setChangeType("minor");
        ver.setChangeLog("初始创建流程草稿");
        ver.setIsRollback(0);
        ver.setCreateBy(operator);
        ver.setCreateTime(now);
        ver.setUpdateTime(now);
        versionMapper.insert(ver);

        DefinitionItemVO vo = new DefinitionItemVO();
        vo.setDefinitionId(defId);
        vo.setProcessKey(key);
        vo.setProcessName(def.getProcessName());
        vo.setStatus(def.getStatus());
        vo.setDraftVersionId(verId);
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long tenantId, String definitionId, String status) {
        WfDefinition def = requireDef(tenantId, definitionId);
        if ("ACTIVE".equalsIgnoreCase(status) && def.getActiveVersionId() == null) {
            throw WorkflowException.invalidState("流程尚未发布任何版本，请先在流程设计器中发布");
        }
        def.setStatus(status.toUpperCase());
        def.setUpdateBy(UserContext.getUserName());
        def.setUpdateTime(LocalDateTime.now());
        definitionMapper.updateById(def);
        auditService.record("DEFINITION_STATUS", "DEFINITION", definitionId, def.getProcessName(),
                "状态变更为 " + def.getStatus(), Map.of("status", def.getStatus()));
    }

    @Transactional(rollbackFor = Exception.class)
    public void archive(Long tenantId, String definitionId) {
        WfDefinition def = requireDef(tenantId, definitionId);
        def.setStatus("ARCHIVED");
        def.setArchivedAt(LocalDateTime.now());
        def.setArchivedBy(UserContext.getUserName());
        def.setUpdateBy(UserContext.getUserName());
        def.setUpdateTime(LocalDateTime.now());
        definitionMapper.updateById(def);
        auditService.record("DEFINITION_ARCHIVE", "DEFINITION", definitionId, def.getProcessName(), "归档流程", null);
    }

    @Transactional(rollbackFor = Exception.class)
    public void restore(Long tenantId, String definitionId) {
        WfDefinition def = requireDef(tenantId, definitionId);
        def.setStatus(def.getActiveVersionId() != null ? "DISABLED" : "DRAFT");
        def.setArchivedAt(null);
        def.setArchivedBy(null);
        def.setUpdateBy(UserContext.getUserName());
        def.setUpdateTime(LocalDateTime.now());
        definitionMapper.updateById(def);
        auditService.record("DEFINITION_RESTORE", "DEFINITION", definitionId, def.getProcessName(), "从归档恢复流程", null);
    }

    @Audit(name = "删除流程定义", spel = "#definitionId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteDefinition(Long tenantId, String definitionId) {
        WfDefinition def = requireDef(tenantId, definitionId);
        long running = instanceMapper.countRunningByDefinition(tenantId, definitionId);
        if (running > 0L) {
            throw WorkflowException.conflict("该流程存在 " + running + " 条在途运行实例，禁止删除");
        }
        definitionMapper.deleteById(definitionId);
        auditService.record("DEFINITION_DELETE", "DEFINITION", definitionId, def.getProcessName(), "删除流程定义", null);
    }

    public List<DefinitionVersionVO> listVersions(Long tenantId, String definitionId) {
        requireDef(tenantId, definitionId);
        List<WfDefinitionVersion> list = versionMapper.selectByDefinitionId(tenantId, definitionId);
        List<DefinitionVersionVO> out = new ArrayList<>();
        for (WfDefinitionVersion v : list) {
            DefinitionVersionVO vo = new DefinitionVersionVO();
            vo.setVersionId(v.getVersionId());
            vo.setDefinitionId(v.getDefinitionId());
            vo.setVersionNo(v.getVersionNo());
            vo.setSemanticVersion(v.getSemanticVersion());
            vo.setStatus(v.getStatus());
            vo.setFormId(v.getFormId());
            vo.setFormVersionNo(v.getFormVersionNo());
            vo.setModelDigest(v.getModelDigest());
            vo.setChangeType(v.getChangeType());
            vo.setChangeLog(v.getChangeLog());
            vo.setIsRollback(v.getIsRollback() != null && v.getIsRollback() == 1);
            vo.setRollbackFromVer(v.getRollbackFromVer());
            vo.setPublishedByName(v.getPublishedByName());
            vo.setPublishedAt(v.getPublishedAt());
            vo.setCreateTime(v.getCreateTime());
            vo.setRunningInstanceCount(instanceMapper.countRunningByVersion(tenantId, v.getVersionId()));
            out.add(vo);
        }
        return out;
    }

    public VersionDiffVO compareVersions(Long tenantId, String definitionId, int fromVer, int toVer) {
        WfDefinitionVersion v1 = versionMapper.selectByDefAndVersionNo(tenantId, definitionId, fromVer);
        WfDefinitionVersion v2 = versionMapper.selectByDefAndVersionNo(tenantId, definitionId, toVer);
        if (v1 == null || v2 == null) {
            throw WorkflowException.notFound("待对比的流程版本不存在");
        }
        WorkflowGraphDsl g1 = graphCompiler.compile(v1.getGraphJson()).getDsl();
        WorkflowGraphDsl g2 = graphCompiler.compile(v2.getGraphJson()).getDsl();

        VersionDiffVO diff = new VersionDiffVO();
        diff.setFromVersionNo(fromVer);
        diff.setToVersionNo(toVer);

        Map<String, NodeDef> n1 = toNodeMap(g1);
        Map<String, NodeDef> n2 = toNodeMap(g2);
        for (Map.Entry<String, NodeDef> e : n2.entrySet()) {
            if (!n1.containsKey(e.getKey())) {
                diff.getNodeDiffs().add(entry(e.getKey(), e.getValue().getTitle(), "ADDED", null, summarizeNode(e.getValue())));
            } else {
                String s1 = summarizeNode(n1.get(e.getKey()));
                String s2 = summarizeNode(e.getValue());
                if (!s1.equals(s2)) {
                    diff.getNodeDiffs().add(entry(e.getKey(), e.getValue().getTitle(), "MODIFIED", s1, s2));
                }
            }
        }
        for (Map.Entry<String, NodeDef> e : n1.entrySet()) {
            if (!n2.containsKey(e.getKey())) {
                diff.getNodeDiffs().add(entry(e.getKey(), e.getValue().getTitle(), "REMOVED", summarizeNode(e.getValue()), null));
            }
        }

        Map<String, EdgeDef> e1 = toEdgeMap(g1);
        Map<String, EdgeDef> e2 = toEdgeMap(g2);
        for (Map.Entry<String, EdgeDef> e : e2.entrySet()) {
            if (!e1.containsKey(e.getKey())) {
                diff.getEdgeDiffs().add(entry(e.getKey(), e.getValue().getLabel(), "ADDED", null, e.getValue().getSource() + " -> " + e.getValue().getTarget()));
            }
        }
        for (Map.Entry<String, EdgeDef> e : e1.entrySet()) {
            if (!e2.containsKey(e.getKey())) {
                diff.getEdgeDiffs().add(entry(e.getKey(), e.getValue().getLabel(), "REMOVED", e.getValue().getSource() + " -> " + e.getValue().getTarget(), null));
            }
        }
        return diff;
    }

    @Transactional(rollbackFor = Exception.class)
    public DefinitionVersionVO rollbackVersion(Long tenantId, String definitionId, RollbackReq req) {
        WfDefinition def = requireDef(tenantId, definitionId);
        WfDefinitionVersion target = versionMapper.selectByDefAndVersionNo(tenantId, definitionId, req.getTargetVersionNo());
        if (target == null) {
            throw WorkflowException.notFound("回滚目标版本不存在: v" + req.getTargetVersionNo());
        }
        int nextNo = versionMapper.selectMaxVersionNo(tenantId, definitionId) + 1;
        String newVerId = "wfv_" + UUID.randomUUID().toString().replace("-", "");
        LocalDateTime now = LocalDateTime.now();

        WfDefinitionVersion created = new WfDefinitionVersion();
        created.setVersionId(newVerId);
        created.setTenantId(tenantId);
        created.setDefinitionId(definitionId);
        created.setProcessKey(def.getProcessKey());
        created.setVersionNo(nextNo);
        created.setSemanticVersion(nextNo + ".0.0");
        created.setStatus("PUBLISHED");
        created.setFormId(target.getFormId());
        created.setFormVersionNo(target.getFormVersionNo());
        created.setGraphJson(target.getGraphJson());
        created.setSettingsJson(target.getSettingsJson());
        created.setModelDigest(target.getModelDigest());
        created.setChangeType("major");
        created.setChangeLog(req.getChangeLog() != null ? req.getChangeLog() : ("回滚至 v" + target.getVersionNo()));
        created.setIsRollback(1);
        created.setRollbackFromVer(target.getVersionNo());
        created.setPublishedBy(UserContext.getUserId());
        created.setPublishedByName(UserContext.getUserName());
        created.setPublishedAt(now);
        created.setCreateBy(UserContext.getUserName());
        created.setCreateTime(now);
        created.setUpdateTime(now);
        versionMapper.insert(created);
        versionMapper.deprecatePublishedVersions(tenantId, definitionId, newVerId);

        // 克隆目标版本的字段权限到新版本
        List<WfNodeFieldPermission> oldPerms = permissionMapper.selectByVersionId(tenantId, target.getVersionId());
        if (!oldPerms.isEmpty()) {
            List<WfNodeFieldPermission> cloned = new ArrayList<>();
            for (WfNodeFieldPermission p : oldPerms) {
                WfNodeFieldPermission np = new WfNodeFieldPermission();
                np.setTenantId(tenantId);
                np.setDefinitionVersionId(newVerId);
                np.setNodeKey(p.getNodeKey());
                np.setFieldId(p.getFieldId());
                np.setVisibleFlag(p.getVisibleFlag());
                np.setEditableFlag(p.getEditableFlag());
                np.setRequiredFlag(p.getRequiredFlag());
                np.setMaskRule(p.getMaskRule());
                cloned.add(np);
            }
            permissionMapper.batchInsert(cloned);
        }

        def.setActiveVersionId(newVerId);
        def.setActiveVersionNo(nextNo);
        def.setStatus("ACTIVE");
        def.setUpdateBy(UserContext.getUserName());
        def.setUpdateTime(now);
        definitionMapper.updateById(def);

        auditService.record("DEFINITION_ROLLBACK", "DEFINITION", definitionId, def.getProcessName(),
                "回滚至 v" + target.getVersionNo(), Map.of("newVersionNo", nextNo));

        DefinitionVersionVO vo = new DefinitionVersionVO();
        vo.setVersionId(newVerId);
        vo.setDefinitionId(definitionId);
        vo.setVersionNo(nextNo);
        vo.setSemanticVersion(created.getSemanticVersion());
        vo.setStatus("PUBLISHED");
        vo.setIsRollback(true);
        vo.setRollbackFromVer(target.getVersionNo());
        return vo;
    }

    public List<HotMigrationLogVO> listHotMigrations(Long tenantId, String definitionId) {
        List<WfHotMigrationLog> list = hotMigrationLogMapper.selectByDefinitionId(tenantId, definitionId);
        List<HotMigrationLogVO> out = new ArrayList<>();
        for (WfHotMigrationLog log : list) {
            HotMigrationLogVO vo = new HotMigrationLogVO();
            vo.setId(log.getId());
            vo.setDefinitionId(log.getDefinitionId());
            vo.setFromVersionNo(log.getFromVersionNo());
            vo.setToVersionNo(log.getToVersionNo());
            vo.setMigrationMode(log.getMigrationMode());
            vo.setTotalCount(log.getTotalCount());
            vo.setMigratedCount(log.getMigratedCount());
            vo.setSkippedCount(log.getSkippedCount());
            vo.setFailedCount(log.getFailedCount());
            vo.setExecutedByName(log.getExecutedByName());
            vo.setExecutedAt(log.getExecutedAt());
            out.add(vo);
        }
        return out;
    }

    public PackageExportVO exportPackage(Long tenantId, List<String> definitionIds) {
        List<WfDefinition> defs = (definitionIds != null && !definitionIds.isEmpty())
                ? definitionMapper.selectByIds(tenantId, definitionIds)
                : List.of();
        List<Map<String, Object>> bundles = new ArrayList<>();
        for (WfDefinition def : defs) {
            String verId = def.getActiveVersionId() != null ? def.getActiveVersionId() : def.getDraftVersionId();
            WfDefinitionVersion ver = verId != null ? versionMapper.selectByTenantAndId(tenantId, verId) : null;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("processKey", def.getProcessKey());
            item.put("processName", def.getProcessName());
            item.put("businessType", def.getBusinessType());
            item.put("description", def.getDescription());
            item.put("icon", def.getIcon());
            item.put("graphJson", ver != null ? ver.getGraphJson() : null);
            bundles.add(item);
        }
        Map<String, Object> pkg = new LinkedHashMap<>();
        pkg.put("formatVersion", "2.1");
        pkg.put("exportedAt", LocalDateTime.now().toString());
        pkg.put("definitions", bundles);

        PackageExportVO vo = new PackageExportVO();
        vo.setExportedAt(LocalDateTime.now().toString());
        vo.setDefinitionCount(bundles.size());
        vo.setFormCount(0);
        vo.setPackageJson(writeJson(pkg));
        return vo;
    }

    public PackageImportResultVO validateImportPackage(Long tenantId, PackageImportReq req) {
        return handleImport(tenantId, req, false);
    }

    @Transactional(rollbackFor = Exception.class)
    public PackageImportResultVO applyImportPackage(Long tenantId, PackageImportReq req) {
        return handleImport(tenantId, req, true);
    }

    private PackageImportResultVO handleImport(Long tenantId, PackageImportReq req, boolean apply) {
        PackageImportResultVO vo = new PackageImportResultVO();
        if (req == null || req.getPackageJson() == null || req.getPackageJson().isBlank()) {
            vo.setValid(false);
            vo.getErrors().add("导入包 JSON 内容不能为空");
            return vo;
        }
        try {
            Map<String, Object> root = objectMapper.readValue(req.getPackageJson(), new TypeReference<Map<String, Object>>() {});
            Object defsObj = root.get("definitions");
            if (!(defsObj instanceof List<?> defList)) {
                vo.setValid(false);
                vo.getErrors().add("导入包缺少 definitions 数组");
                return vo;
            }
            vo.setDefinitionCount(defList.size());
            vo.setValid(true);
            for (Object itemObj : defList) {
                if (!(itemObj instanceof Map<?, ?> map)) {
                    continue;
                }
                String key = map.get("processKey") != null ? String.valueOf(map.get("processKey")) : null;
                String name = map.get("processName") != null ? String.valueOf(map.get("processName")) : "导入流程";
                WfDefinition existing = key != null ? definitionMapper.selectByTenantAndKey(tenantId, key) : null;
                if (existing != null) {
                    vo.getConflicts().add("流程 Key 冲突: " + key + "（" + name + "）");
                    if ("SKIP".equalsIgnoreCase(req.getConflictStrategy())) {
                        vo.setSkippedCount(vo.getSkippedCount() + 1);
                        continue;
                    }
                    if ("RENAME".equalsIgnoreCase(req.getConflictStrategy())) {
                        key = key + "_imp_" + (System.currentTimeMillis() % 10000);
                    }
                }
                if (apply) {
                    DefinitionSaveReq create = new DefinitionSaveReq();
                    create.setProcessKey(key);
                    create.setProcessName(name);
                    create.setCategoryId(req.getTargetCategoryId());
                    create.setDescription(map.get("description") != null ? String.valueOf(map.get("description")) : null);
                    createDefinition(tenantId, create);
                    vo.setImportedCount(vo.getImportedCount() + 1);
                }
            }
        } catch (Exception ex) {
            vo.setValid(false);
            vo.getErrors().add("解析导入包失败: " + ex.getMessage());
        }
        return vo;
    }

    private WfDefinition requireDef(Long tenantId, String definitionId) {
        WfDefinition def = definitionMapper.selectByTenantAndId(tenantId, definitionId);
        if (def == null) {
            throw WorkflowException.notFound("流程定义不存在: " + definitionId);
        }
        return def;
    }

    private WorkflowGraphDsl buildStarterGraph() {
        WorkflowGraphDsl dsl = new WorkflowGraphDsl();
        NodeDef start = new NodeDef();
        start.setId("node_start");
        start.setType("START");
        start.setTitle("发起申请");
        start.getPosition().setX(360);
        start.getPosition().setY(40);

        NodeDef approve = new NodeDef();
        approve.setId("node_approve_1");
        approve.setType("APPROVAL");
        approve.setTitle("部门主管审批");
        approve.getPosition().setX(360);
        approve.getPosition().setY(180);
        approve.getConfig().setApproverSource("DEPT_MANAGER");
        approve.getConfig().setSignMode("SINGLE");

        NodeDef end = new NodeDef();
        end.setId("node_end");
        end.setType("END");
        end.setTitle("审批结束");
        end.getPosition().setX(360);
        end.getPosition().setY(320);

        EdgeDef e1 = new EdgeDef();
        e1.setId("edge_1");
        e1.setSource("node_start");
        e1.setTarget("node_approve_1");
        e1.setIsDefault(true);

        EdgeDef e2 = new EdgeDef();
        e2.setId("edge_2");
        e2.setSource("node_approve_1");
        e2.setTarget("node_end");
        e2.setIsDefault(true);

        dsl.setNodes(List.of(start, approve, end));
        dsl.setEdges(List.of(e1, e2));
        return dsl;
    }

    private Map<String, NodeDef> toNodeMap(WorkflowGraphDsl dsl) {
        Map<String, NodeDef> map = new LinkedHashMap<>();
        if (dsl.getNodes() != null) {
            for (NodeDef n : dsl.getNodes()) {
                map.put(n.getId(), n);
            }
        }
        return map;
    }

    private Map<String, EdgeDef> toEdgeMap(WorkflowGraphDsl dsl) {
        Map<String, EdgeDef> map = new LinkedHashMap<>();
        if (dsl.getEdges() != null) {
            for (EdgeDef e : dsl.getEdges()) {
                String k = e.getId() != null ? e.getId() : (e.getSource() + "->" + e.getTarget());
                map.put(k, e);
            }
        }
        return map;
    }

    private String summarizeNode(NodeDef n) {
        String src = n.getConfig() != null ? Objects.toString(n.getConfig().getApproverSource(), "-") : "-";
        String sign = n.getConfig() != null ? Objects.toString(n.getConfig().getSignMode(), "-") : "-";
        return "类型=" + n.getType() + ", 标题=" + n.getTitle() + ", 审批人策略=" + src + ", 签核=" + sign;
    }

    private DiffEntryVO entry(String id, String name, String type, String before, String after) {
        DiffEntryVO vo = new DiffEntryVO();
        vo.setTargetId(id);
        vo.setTargetName(name);
        vo.setChangeType(type);
        vo.setBeforeSummary(before);
        vo.setAfterSummary(after);
        return vo;
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
