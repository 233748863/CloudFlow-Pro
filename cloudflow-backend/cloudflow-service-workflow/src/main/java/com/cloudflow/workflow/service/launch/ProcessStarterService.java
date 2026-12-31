package com.cloudflow.workflow.service.launch;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.ProcessStartResult;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeDef;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeRegistry;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.GovernanceContract;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.dto.inner.BusinessProcessInvalidateReq;
import com.cloudflow.workflow.domain.dto.inner.InternalProcessStartReq;
import com.cloudflow.workflow.domain.dto.launch.LaunchDtos.LaunchSubmitReq;
import com.cloudflow.workflow.domain.dto.launch.LaunchDtos.RoutePreviewReq;
import com.cloudflow.workflow.domain.entity.WfDefinition;
import com.cloudflow.workflow.domain.entity.WfDefinitionVersion;
import com.cloudflow.workflow.domain.entity.WfFormVersion;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfTaskActionLog;
import com.cloudflow.workflow.domain.entity.WfTaskCandidate;
import com.cloudflow.workflow.domain.enums.ActionType;
import com.cloudflow.workflow.domain.enums.InstanceStatus;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.ActionResultVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.FieldPermissionVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.InitiatorSelectNodeVO;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.LaunchWorkspaceVO;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.RoutePreviewVO;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.core.ExecutionEngine;
import com.cloudflow.workflow.engine.core.GraphCompiler;
import com.cloudflow.workflow.engine.core.GraphCompiler.CompiledGraph;
import com.cloudflow.workflow.engine.governance.DuplicateGuardValidator;
import com.cloudflow.workflow.engine.governance.GovernancePolicy;
import com.cloudflow.workflow.engine.simulation.InMemorySimulator;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.lock.InstanceLockManager;
import com.cloudflow.workflow.mapper.WfDefinitionMapper;
import com.cloudflow.workflow.mapper.WfDefinitionVersionMapper;
import com.cloudflow.workflow.mapper.WfFormVersionMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfLaunchDraftMapper;
import com.cloudflow.workflow.mapper.WfTaskActionLogMapper;
import com.cloudflow.workflow.mapper.WfTaskCandidateMapper;
import com.cloudflow.workflow.service.form.FormPermissionProjector;
import com.cloudflow.workflow.service.form.FormSchemaValidator;
import com.cloudflow.workflow.service.form.FormSequenceService;
import com.cloudflow.workflow.service.integration.WorkflowDirectoryService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 统一流程发起工作台、实时路径预演、外部/内部提交发起与业务撤单作废服务。
 */
@Service
@RequiredArgsConstructor
public class ProcessStarterService {

    private final WfDefinitionMapper definitionMapper;
    private final WfDefinitionVersionMapper versionMapper;
    private final WfFormVersionMapper formVersionMapper;
    private final WfInstanceMapper instanceMapper;
    private final WfLaunchDraftMapper draftMapper;
    private final WfTaskCandidateMapper candidateMapper;
    private final WfTaskActionLogMapper actionLogMapper;
    private final GraphCompiler graphCompiler;
    private final ExecutionEngine executionEngine;
    private final InMemorySimulator inMemorySimulator;
    private final GovernancePolicy governancePolicy;
    private final DuplicateGuardValidator duplicateGuardValidator;
    private final FormSchemaValidator formSchemaValidator;
    private final FormPermissionProjector permissionProjector;
    private final FormSequenceService sequenceService;
    private final InstanceLinkService instanceLinkService;
    private final LaunchDraftService draftService;
    private final WorkflowDirectoryService directoryService;
    private final BusinessTypeRegistry businessTypeRegistry;
    private final InstanceLockManager lockManager;
    private final ObjectMapper objectMapper;

    public LaunchWorkspaceVO loadLaunchWorkspace(Long tenantId, Long userId, String definitionId, String draftId) {
        WfDefinition def = definitionMapper.selectByTenantAndId(tenantId, definitionId);
        if (def == null || def.getActiveVersionId() == null) {
            throw WorkflowException.notFound("流程定义未发布或不存在");
        }
        WfDefinitionVersion ver = versionMapper.selectByTenantAndId(tenantId, def.getActiveVersionId());
        CompiledGraph graph = graphCompiler.compile(ver.getGraphJson());
        FormSchemaDsl schema = loadFormSchema(tenantId, ver.getFormId(), ver.getFormVersionNo());
        Map<String, FieldPermissionVO> perms = permissionProjector.resolvePermissions(
                tenantId, ver.getVersionId(), FormPermissionProjector.START_NODE_KEY, schema, true);

        LaunchWorkspaceVO vo = new LaunchWorkspaceVO();
        vo.setDefinitionId(def.getDefinitionId());
        vo.setDefinitionVersionId(ver.getVersionId());
        vo.setProcessKey(def.getProcessKey());
        vo.setProcessName(def.getProcessName());
        vo.setFormId(ver.getFormId());
        vo.setFormVersionNo(ver.getFormVersionNo());
        vo.setFormSchema(schema);
        vo.setFieldPermissions(perms);

        String starterName = directoryService.getUserDisplayName(tenantId, userId);
        String template = graph.getDsl().getSettings() != null && graph.getDsl().getSettings().getTitleTemplate() != null
                ? graph.getDsl().getSettings().getTitleTemplate() : "{starterName}-{processName}-{date}";
        vo.setDefaultTitle(template.replace("{starterName}", starterName)
                .replace("{processName}", def.getProcessName())
                .replace("{date}", LocalDate.now().toString()));

        boolean allowExtraCc = false;
        for (NodeDef node : graph.getNodeMap().values()) {
            NodeType type = NodeType.parse(node.getType());
            NodeConfig cfg = node.getConfig();
            if (cfg == null) {
                continue;
            }
            if (type == NodeType.CC && Boolean.TRUE.equals(cfg.getAllowInitiatorExtraCc())) {
                allowExtraCc = true;
            }
            if ((type == NodeType.APPROVAL || type == NodeType.HANDLING)
                    && "INITIATOR_SELECTED".equalsIgnoreCase(cfg.getApproverSource())) {
                InitiatorSelectNodeVO sel = new InitiatorSelectNodeVO();
                sel.setNodeKey(node.getId());
                sel.setNodeName(node.getTitle());
                if (cfg.getInitiatorSelectConfig() != null) {
                    sel.setCandidateType(cfg.getInitiatorSelectConfig().getCandidateType());
                    sel.setCandidateIds(cfg.getInitiatorSelectConfig().getCandidateIds());
                    sel.setMin(cfg.getInitiatorSelectConfig().getMin());
                    sel.setMax(cfg.getInitiatorSelectConfig().getMax());
                } else {
                    sel.setCandidateType("ALL");
                    sel.setMin(1);
                    sel.setMax(5);
                }
                vo.getInitiatorSelectNodes().add(sel);
            }
        }
        vo.setAllowExtraCc(allowExtraCc);
        vo.setDraft(draftService.getDraft(tenantId, userId, definitionId, draftId));
        return vo;
    }

    public RoutePreviewVO previewRoute(Long tenantId, Long userId, RoutePreviewReq req) {
        WfDefinition def = definitionMapper.selectByTenantAndId(tenantId, req.getDefinitionId());
        if (def == null) {
            throw WorkflowException.notFound("流程定义不存在");
        }
        String verId = req.getDefinitionVersionId() != null ? req.getDefinitionVersionId() : def.getActiveVersionId();
        WfDefinitionVersion ver = versionMapper.selectByTenantAndId(tenantId, verId);
        if (ver == null) {
            throw WorkflowException.notFound("流程版本不存在");
        }
        CompiledGraph graph = graphCompiler.compile(ver.getGraphJson());
        Long effectiveStarter = req.getStartUserId() != null ? req.getStartUserId() : userId;
        return inMemorySimulator.previewRoute(tenantId, graph.getDsl(), effectiveStarter, req.getFormData(), req.getNodeAssignees());
    }

    @Transactional(rollbackFor = Exception.class)
    public ProcessStartResult submitExternal(Long tenantId, Long userId, LaunchSubmitReq req) {
        WfDefinition def = definitionMapper.selectByTenantAndId(tenantId, req.getDefinitionId());
        if (def == null || !"ACTIVE".equals(def.getStatus()) || def.getActiveVersionId() == null) {
            throw WorkflowException.invalidState("该流程尚未启用或未发布，无法发起申请");
        }
        String bizKey = "WF:" + def.getProcessKey() + ":" + UUID.randomUUID().toString().replace("-", "");
        DirectoryUserVO starter = directoryService.getUser(tenantId, userId);
        String starterName = starter != null ? starter.displayName() : UserContext.getUserName();
        Long startDeptId = starter != null ? starter.getDeptId() : null;

        ProcessStartResult result = startCore(
                tenantId, def, bizKey, userId, starterName, startDeptId,
                req.getTitle(), req.getPriority(),
                req.getFormData() != null ? new LinkedHashMap<>(req.getFormData()) : new LinkedHashMap<>(),
                new LinkedHashMap<>(), req.getNodeAssignees(), req.getExtraCcUserIds(),
                new GovernanceContract(), true);

        if (req.getDraftId() != null && !req.getDraftId().isBlank()) {
            draftMapper.deleteById(req.getDraftId());
        } else {
            com.cloudflow.workflow.domain.entity.WfLaunchDraft existingDraft =
                    draftMapper.selectByUserAndDef(tenantId, userId, def.getDefinitionId());
            if (existingDraft != null) {
                draftMapper.deleteById(existingDraft.getDraftId());
            }
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public ProcessStartResult startInternal(InternalProcessStartReq req) {
        Long tenantId = req.getTenantId();
        if (tenantId == null) {
            throw WorkflowException.validationError("tenantId 不能为空");
        }
        // 幂等检查：相同 businessKey 已存在运行中实例时直接返回原实例
        if (req.getBusinessKey() != null && !req.getBusinessKey().isBlank()) {
            WfInstance existing = instanceMapper.selectByTenantAndBizKey(tenantId, req.getBusinessKey().trim());
            if (existing != null) {
                return new ProcessStartResult(existing.getInstanceId(), existing.getProcessNo());
            }
        }
        WfDefinition def = definitionMapper.selectByTenantAndKey(tenantId, req.getProcessDefKey());
        if (def == null || def.getActiveVersionId() == null) {
            throw WorkflowException.notFound("未找到已发布的流程定义: " + req.getProcessDefKey());
        }
        Long starterId = req.getStartUserId() != null ? req.getStartUserId() : UserContext.getUserId();
        DirectoryUserVO starter = starterId != null ? directoryService.getUser(tenantId, starterId) : null;
        String starterName = req.getStartUserName() != null && !req.getStartUserName().isBlank()
                ? req.getStartUserName()
                : (starter != null ? starter.displayName() : "系统用户");
        Long startDeptId = starter != null ? starter.getDeptId() : null;

        Map<String, Object> bizVars = req.getVariables() != null
                ? new LinkedHashMap<>(req.getVariables()) : new LinkedHashMap<>();
        String title = bizVars.get("_title") != null ? String.valueOf(bizVars.get("_title")) : null;
        String bizKey = req.getBusinessKey() != null && !req.getBusinessKey().isBlank()
                ? req.getBusinessKey().trim()
                : (def.getProcessKey() + ":" + UUID.randomUUID().toString().replace("-", ""));

        return startCore(
                tenantId, def, bizKey, starterId != null ? starterId : 1L, starterName, startDeptId,
                title, "NORMAL", new LinkedHashMap<>(bizVars), bizVars,
                req.getNodeAssignees(), null,
                req.getGovernance() != null ? req.getGovernance() : new GovernanceContract(), false);
    }

    /**
     * 业务端主动撤单作废接口（统一通过分布式实例锁保护，支持 instanceId / businessKey / businessType+businessId 三种定位方式）。
     */
    public ActionResultVO invalidateByBusiness(BusinessProcessInvalidateReq req) {
        Long tenantId = req.getTenantId();
        WfInstance target = locateForInvalidate(tenantId, req);
        ActionResultVO vo = new ActionResultVO();
        if (target == null) {
            vo.setMessage("未找到对应流程实例，视为已作废");
            return vo;
        }
        return lockManager.executeWithLock(tenantId, target.getInstanceId(), 10, 30, () -> {
            WfInstance locked = instanceMapper.selectByTenantAndId(tenantId, target.getInstanceId());
            if (locked == null || InstanceStatus.parse(locked.getStatus()).isTerminal()) {
                vo.setInstanceId(target.getInstanceId());
                vo.setInstanceStatus(locked != null ? locked.getStatus() : InstanceStatus.INVALIDATED.name());
                vo.setMessage("流程实例已处于终态，幂等返回");
                return vo;
            }
            ExecutionContext ctx = executionEngine.buildContext(
                    locked, UserContext.getUserId(),
                    UserContext.getUserName() != null ? UserContext.getUserName() : "业务系统",
                    req.getReason() != null ? req.getReason() : "业务单据主动撤回作废");
            executionEngine.completeInstance(ctx, InstanceStatus.INVALIDATED, ctx.getComment(), ctx.getComment());
            recordActionLog(locked, ActionType.WITHDRAW, ctx.getOperatorId(), ctx.getOperatorName(), ctx.getComment());

            vo.setInstanceId(locked.getInstanceId());
            vo.setInstanceStatus(InstanceStatus.INVALIDATED.name());
            vo.setMessage("流程已成功作废");
            return vo;
        });
    }

    private ProcessStartResult startCore(Long tenantId, WfDefinition def, String businessKey,
                                         Long startUserId, String startUserName, Long startDeptId,
                                         String customTitle, String priority,
                                         Map<String, Object> formData, Map<String, Object> businessVars,
                                         Map<String, List<Long>> nodeAssignees, List<Long> extraCcUserIds,
                                         GovernanceContract governance, boolean strictFormValidation) {
        WfDefinitionVersion ver = versionMapper.selectByTenantAndId(tenantId, def.getActiveVersionId());
        if (ver == null) {
            throw WorkflowException.notFound("流程发布版本缺失: " + def.getActiveVersionId());
        }
        governancePolicy.verifyDefinitionIntegrity(governance, def.getDefinitionId(), ver.getModelDigest());
        CompiledGraph graph = graphCompiler.compile(ver.getGraphJson());
        FormSchemaDsl schema = loadFormSchema(tenantId, ver.getFormId(), ver.getFormVersionNo());

        // 1. 原子生成表单自动流水号字段
        sequenceService.populateSerialFields(tenantId, ver.getFormId(), schema, formData);

        // 2. 强校验表单字段与跨字段业务规则
        if (strictFormValidation && schema != null && !schema.getItems().isEmpty()) {
            Map<String, FieldPermissionVO> startPerms = permissionProjector.resolvePermissions(
                    tenantId, ver.getVersionId(), FormPermissionProjector.START_NODE_KEY, schema, true);
            formSchemaValidator.validateSubmission(schema, formData, startPerms, true);
        }

        // 3. 流程防重与日期区间重叠拦截
        if (graph.getDsl().getSettings() != null) {
            duplicateGuardValidator.validateBeforeStart(
                    tenantId, startUserId, def.getProcessKey(), graph.getDsl().getSettings().getDuplicateGuard(), formData);
        }

        // 4. 校验发起人自选审批人完整性
        validateInitiatorSelected(graph, nodeAssignees, governance);

        // 5. 解析标准业务类型与回调通道
        String rawBizType = businessVars.get("businessType") != null
                ? String.valueOf(businessVars.get("businessType")) : def.getBusinessType();
        BusinessTypeDef bizDef = rawBizType != null ? businessTypeRegistry.find(rawBizType).orElse(null) : null;
        String canonicalBizType = bizDef != null ? bizDef.getCode() : rawBizType;
        Long bizId = parseLong(businessVars.get("businessId"));
        String bizNo = businessVars.get("businessNo") != null ? String.valueOf(businessVars.get("businessNo")) : null;
        String streamKey = businessVars.get("callbackStreamKey") != null
                ? String.valueOf(businessVars.get("callbackStreamKey"))
                : (bizDef != null ? bizDef.getCallbackStreamKey() : null);

        String processNo = sequenceService.nextProcessNo(tenantId, def.getProcessKey());
        String finalTitle = customTitle != null && !customTitle.isBlank()
                ? customTitle.trim()
                : (startUserName + "-" + def.getProcessName() + "-" + LocalDate.now());

        WfInstance instance = new WfInstance();
        instance.setInstanceId("wfi_" + UUID.randomUUID().toString().replace("-", ""));
        instance.setTenantId(tenantId);
        instance.setDefinitionId(def.getDefinitionId());
        instance.setDefinitionVersionId(ver.getVersionId());
        instance.setProcessKey(def.getProcessKey());
        instance.setProcessName(def.getProcessName());
        instance.setFormId(ver.getFormId());
        instance.setFormVersionNo(ver.getFormVersionNo());
        instance.setProcessNo(processNo);
        instance.setTitle(finalTitle);
        instance.setBusinessType(canonicalBizType);
        instance.setBusinessId(bizId);
        instance.setBusinessNo(bizNo);
        instance.setBusinessKey(businessKey);
        instance.setCallbackStreamKey(streamKey);
        instance.setPriority(priority != null && !priority.isBlank() ? priority : "NORMAL");
        instance.setStatus(InstanceStatus.RUNNING.name());
        instance.setStartUserId(startUserId);
        instance.setStartUserName(startUserName);
        instance.setStartDeptId(startDeptId);
        instance.setStarterLeft(0);
        instance.setStartTime(LocalDateTime.now());
        instance.setNodeCount(0);
        instance.setTaskCount(0);
        instance.setDeleted(0);
        try {
            instance.setFormDataJson(objectMapper.writeValueAsString(formData));
            instance.setBusinessVarsJson(objectMapper.writeValueAsString(businessVars));
            Map<String, Object> engineState = new LinkedHashMap<>();
            if (extraCcUserIds != null && !extraCcUserIds.isEmpty()) {
                engineState.put("extraCcUserIds", extraCcUserIds);
            }
            instance.setEngineStateJson(objectMapper.writeValueAsString(engineState));
            instance.setGovernanceJson(governancePolicy.serialize(governance));
        } catch (Exception ex) {
            throw WorkflowException.validationError("流程实例数据序列化失败");
        }
        instanceMapper.insert(instance);

        // 6. 建立关联审批单独占防重引用
        instanceLinkService.createLinksForStart(instance, schema, formData);

        // 7. 持久化发起人自选审批人
        persistInitiatorCandidates(instance, nodeAssignees);

        // 8. 记录发起轨迹
        recordActionLog(instance, ActionType.SUBMIT, startUserId, startUserName, "发起流程申请");

        // 9. 推进引擎从 START 节点开始运行
        ExecutionContext ctx = executionEngine.buildContext(instance, startUserId, startUserName, "发起流程");
        if (nodeAssignees != null) {
            ctx.setInitiatorSelected(nodeAssignees);
        }
        if (graph.getStartNode() != null) {
            executionEngine.enterNode(ctx, graph.getStartNode().getId(), "start");
        }
        return new ProcessStartResult(instance.getInstanceId(), instance.getProcessNo());
    }

    private void validateInitiatorSelected(CompiledGraph graph, Map<String, List<Long>> selected, GovernanceContract gov) {
        for (NodeDef node : graph.getNodeMap().values()) {
            NodeConfig cfg = node.getConfig();
            if (cfg == null || !"INITIATOR_SELECTED".equalsIgnoreCase(cfg.getApproverSource())) {
                continue;
            }
            if (governancePolicy.isNodeFrozen(gov, node.getId())) {
                continue;
            }
            List<Long> chosen = selected != null ? selected.get(node.getId()) : null;
            int min = cfg.getInitiatorSelectConfig() != null && cfg.getInitiatorSelectConfig().getMin() != null
                    ? cfg.getInitiatorSelectConfig().getMin() : 1;
            int max = cfg.getInitiatorSelectConfig() != null && cfg.getInitiatorSelectConfig().getMax() != null
                    ? cfg.getInitiatorSelectConfig().getMax() : 10;
            if (chosen == null || chosen.size() < min) {
                throw WorkflowException.validationError("节点「" + node.getTitle() + "」至少需要选择 " + min + " 名审批人");
            }
            if (chosen.size() > max) {
                throw WorkflowException.validationError("节点「" + node.getTitle() + "」最多只能选择 " + max + " 名审批人");
            }
        }
    }

    private void persistInitiatorCandidates(WfInstance instance, Map<String, List<Long>> selected) {
        if (selected == null || selected.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        for (Map.Entry<String, List<Long>> entry : selected.entrySet()) {
            if (entry.getValue() == null) {
                continue;
            }
            for (Long uid : entry.getValue()) {
                if (uid == null) {
                    continue;
                }
                WfTaskCandidate cand = new WfTaskCandidate();
                cand.setCandidateId("cnd_" + UUID.randomUUID().toString().replace("-", ""));
                cand.setTenantId(instance.getTenantId());
                cand.setInstanceId(instance.getInstanceId());
                cand.setNodeKey(entry.getKey());
                cand.setSource("INITIATOR_SELECTED");
                cand.setUserId(uid);
                cand.setUserName(directoryService.getUserDisplayName(instance.getTenantId(), uid));
                cand.setStatus("PENDING");
                cand.setCreateTime(now);
                candidateMapper.insert(cand);
            }
        }
    }

    private WfInstance locateForInvalidate(Long tenantId, BusinessProcessInvalidateReq req) {
        if (req.getProcessInstanceId() != null && !req.getProcessInstanceId().isBlank()) {
            return instanceMapper.selectByTenantAndId(tenantId, req.getProcessInstanceId().trim());
        }
        if (req.getBusinessKey() != null && !req.getBusinessKey().isBlank()) {
            return instanceMapper.selectByTenantAndBizKey(tenantId, req.getBusinessKey().trim());
        }
        if (req.getBusinessType() != null && req.getBusinessId() != null) {
            BusinessTypeDef def = businessTypeRegistry.find(req.getBusinessType()).orElse(null);
            String canonical = def != null ? def.getCode() : req.getBusinessType();
            WfInstance inst = instanceMapper.selectLatestByBiz(tenantId, canonical, req.getBusinessId());
            if (inst == null && !canonical.equals(req.getBusinessType())) {
                inst = instanceMapper.selectLatestByBiz(tenantId, req.getBusinessType(), req.getBusinessId());
            }
            return inst;
        }
        return null;
    }

    private void recordActionLog(WfInstance inst, ActionType type, Long opId, String opName, String comment) {
        WfTaskActionLog log = new WfTaskActionLog();
        log.setActionId("act_" + UUID.randomUUID().toString().replace("-", ""));
        log.setTenantId(inst.getTenantId());
        log.setInstanceId(inst.getInstanceId());
        log.setNodeKey("node_start");
        log.setNodeName("发起申请");
        log.setActionType(type.name());
        log.setOperatorId(opId);
        log.setOperatorName(opName);
        log.setComment(comment);
        log.setVerifiedMode("NONE");
        log.setSourceChannel("WEB");
        log.setCreateTime(LocalDateTime.now());
        actionLogMapper.insert(log);
    }

    private FormSchemaDsl loadFormSchema(Long tenantId, String formId, Integer formVersionNo) {
        if (formId == null || formId.isBlank()) {
            return new FormSchemaDsl();
        }
        WfFormVersion ver = formVersionNo != null
                ? formVersionMapper.selectByFormAndVersion(tenantId, formId, formVersionNo)
                : formVersionMapper.selectLatestByFormId(tenantId, formId);
        return ver != null ? formSchemaValidator.parse(ver.getSchemaJson()) : new FormSchemaDsl();
    }

    private Long parseLong(Object val) {
        if (val instanceof Number n) {
            return n.longValue();
        }
        if (val == null) {
            return null;
        }
        try {
            return Long.parseLong(String.valueOf(val).trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
