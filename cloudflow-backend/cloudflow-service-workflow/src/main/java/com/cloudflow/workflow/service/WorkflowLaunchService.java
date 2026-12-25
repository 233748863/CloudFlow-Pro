package com.cloudflow.workflow.service;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.ProcessStartResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.domain.WfProcessDefinition;
import com.cloudflow.workflow.domain.dto.DraftSaveRequest;
import com.cloudflow.workflow.domain.dto.launch.WorkflowStartCmdDTO;
import com.cloudflow.workflow.domain.vo.DraftDetailVO;
import com.cloudflow.workflow.domain.vo.DraftLaunchContextVO;
import com.cloudflow.workflow.domain.vo.DraftSaveResult;
import com.cloudflow.workflow.domain.vo.DraftSummaryVO;
import com.cloudflow.workflow.domain.vo.ProcessCategoryVO;
import com.cloudflow.workflow.domain.vo.StartableDefinitionVO;
import com.cloudflow.workflow.domain.vo.launch.WorkflowLaunchCatalogVO;
import com.cloudflow.workflow.domain.vo.launch.WorkflowLaunchWorkspaceVO;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfProcessDefinitionMapper;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 发起流程目录与表单发起工作台单接口聚合服务（BFF 2）。
 */
@Service
@RequiredArgsConstructor
public class WorkflowLaunchService {

    private final IProcessCategoryService processCategoryService;
    private final IWfDefinitionService wfDefinitionService;
    private final IWfInstanceService wfInstanceService;
    private final WorkflowLaunchContextService launchContextService;
    private final WorkflowFormAccessService formAccessService;
    private final WfFormDraftService formDraftService;
    private final WfProcessDefinitionMapper processDefinitionMapper;

    public WorkflowLaunchCatalogVO getCatalog(String keyword, Long categoryId) {
        List<ProcessCategoryVO> categoryTree = processCategoryService.listCategoryTree();
        Map<Long, String> categoryNameById = new HashMap<>();
        flattenCategoryNames(categoryTree, categoryNameById);

        PageQuery query = new PageQuery();
        query.setPageNum(1);
        query.setPageSize(200);
        PageResult<StartableDefinitionVO> startablePage = wfDefinitionService.listStartableDefinitions(query);

        PageQuery draftQuery = new PageQuery();
        draftQuery.setPageNum(1);
        draftQuery.setPageSize(200);
        PageResult<DraftSummaryVO> draftsPage = formDraftService.list(draftQuery, null, null);
        Map<String, Long> draftCountsByDefId = new HashMap<>();
        if (draftsPage != null && draftsPage.getItems() != null) {
            for (DraftSummaryVO draft : draftsPage.getItems()) {
                if (draft.definitionId() != null) {
                    draftCountsByDefId.merge(draft.definitionId(), 1L, Long::sum);
                }
            }
        }

        List<WorkflowLaunchCatalogVO.LaunchCatalogItemVO> items = new ArrayList<>();
        if (startablePage != null && startablePage.getItems() != null) {
            for (StartableDefinitionVO def : startablePage.getItems()) {
                WfProcessDefinition entity = processDefinitionMapper.selectById(def.definitionId());
                Long defCatId = entity != null ? entity.getCategoryId() : null;
                if (categoryId != null && !categoryId.equals(defCatId)) {
                    continue;
                }
                if (StringUtils.hasText(keyword)) {
                    String kw = keyword.trim().toLowerCase();
                    boolean matched = (def.processName() != null && def.processName().toLowerCase().contains(kw))
                            || (def.processKey() != null && def.processKey().toLowerCase().contains(kw))
                            || (def.description() != null && def.description().toLowerCase().contains(kw));
                    if (!matched) {
                        continue;
                    }
                }
                String resolvedCategoryName = defCatId != null ? categoryNameById.get(defCatId) : def.category();
                items.add(WorkflowLaunchCatalogVO.LaunchCatalogItemVO.builder()
                        .definitionId(def.definitionId())
                        .processKey(def.processKey())
                        .processName(def.processName())
                        .version(def.version())
                        .formId(def.formId())
                        .categoryId(defCatId)
                        .categoryName(StringUtils.hasText(resolvedCategoryName) ? resolvedCategoryName : def.category())
                        .category(def.category())
                        .tags(def.tags())
                        .description(def.description())
                        .modelValid(def.modelValid())
                        .draftCount(draftCountsByDefId.getOrDefault(def.definitionId(), 0L))
                        .build());
            }
        }

        return WorkflowLaunchCatalogVO.builder()
                .categories(categoryTree)
                .definitions(items)
                .totalDraftCount(draftsPage != null ? draftsPage.getTotal() : 0L)
                .build();
    }

    public WorkflowLaunchWorkspaceVO getLaunchWorkspace(String definitionId, String draftId) {
        DraftLaunchContextVO context = launchContextService.context(definitionId);
        WfProcessDefinition definition = processDefinitionMapper.selectById(definitionId);

        JsonNode filteredFields = null;
        String formName = null;
        Integer formVersion = null;
        if (StringUtils.hasText(context.formId())) {
            WorkflowFormAccessService.ReadContext readContext = formAccessService.start(definitionId);
            if (readContext.form() != null) {
                FormDataPermissionFilter.Projection projection = formAccessService.projection(readContext, Map.of());
                filteredFields = projection.fields();
                formName = readContext.form().getFormName();
                formVersion = readContext.form().getVersion();
            }
        }

        DraftDetailVO draft = null;
        if (StringUtils.hasText(draftId)) {
            draft = formDraftService.detail(draftId);
        } else {
            DraftSummaryVO latestDraft = formDraftService.byDefinition(definitionId);
            if (latestDraft != null && StringUtils.hasText(latestDraft.draftId())) {
                draft = formDraftService.detail(latestDraft.draftId());
            }
        }

        return WorkflowLaunchWorkspaceVO.builder()
                .definitionId(context.definitionId())
                .processDefKey(context.processDefKey())
                .processName(context.definitionName())
                .description(definition != null ? definition.getDescription() : null)
                .version(definition != null ? definition.getVersion() : null)
                .formId(context.formId())
                .formName(formName)
                .formVersion(formVersion)
                .fields(filteredFields)
                .fieldPermissions(context.fieldPermissions())
                .assigneeNodes(context.assigneeNodes())
                .contextHash(context.contextHash())
                .draft(draft)
                .build();
    }

    public R<ProcessStartResult> start(WorkflowStartCmdDTO cmd) {
        if (cmd == null) {
            throw WorkflowException.validationError("发起请求不能为空");
        }
        if (StringUtils.hasText(cmd.getDraftId())) {
            return formDraftService.submit(cmd.getDraftId(), cmd.getExpectedVersion());
        }
        String processKey = cmd.getProcessDefKey();
        if (!StringUtils.hasText(processKey) && StringUtils.hasText(cmd.getDefinitionId())) {
            WfProcessDefinition def = processDefinitionMapper.selectById(cmd.getDefinitionId());
            if (def == null) {
                throw WorkflowException.processNotFound(cmd.getDefinitionId());
            }
            if (UserContext.getTenantId() != null && !UserContext.getTenantId().equals(def.getTenantId())) {
                throw WorkflowException.permissionDenied("无权发起其他租户流程");
            }
            processKey = def.getProcessKey();
        }
        if (!StringUtils.hasText(processKey)) {
            throw WorkflowException.validationError("缺少流程定义标识");
        }
        return wfInstanceService.startProcess(processKey, cmd.getBusinessKey(), cmd.getVariables(), cmd.getNodeAssignees());
    }

    public DraftSaveResult saveDraft(DraftSaveRequest request) {
        return formDraftService.save(request);
    }

    @Audit(name = "删除流程草稿", highRisk = true)
    public void removeDraft(String draftId, Integer expectedVersion) {
        formDraftService.remove(draftId, expectedVersion);
    }

    private void flattenCategoryNames(List<ProcessCategoryVO> nodes, Map<Long, String> target) {
        if (nodes == null) {
            return;
        }
        for (ProcessCategoryVO node : nodes) {
            if (node.getCategoryId() != null) {
                target.put(node.getCategoryId(), node.getCategoryName());
            }
            flattenCategoryNames(node.getChildren(), target);
        }
    }
}
