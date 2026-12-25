package com.cloudflow.workflow.service;

import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.domain.WfFormDefinition;
import com.cloudflow.workflow.domain.WfProcessDefinition;
import com.cloudflow.workflow.domain.dto.designer.WorkflowDesignerSaveDTO;
import com.cloudflow.workflow.domain.vo.FieldPermissionVO;
import com.cloudflow.workflow.domain.vo.FormDefinitionVO;
import com.cloudflow.workflow.domain.vo.ProcessCategoryVO;
import com.cloudflow.workflow.domain.vo.ProcessDefinitionVO;
import com.cloudflow.workflow.domain.vo.WorkflowActionResultVO;
import com.cloudflow.workflow.domain.vo.designer.WorkflowDesignerSaveResultVO;
import com.cloudflow.workflow.domain.vo.designer.WorkflowDesignerViewVO;
import com.cloudflow.workflow.exception.WorkflowException;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 流程设计器单接口聚合与原子保存服务（BFF 3）。
 */
@Service
@RequiredArgsConstructor
public class WorkflowDesignerService {

    private final IWfDefinitionService definitionService;
    private final IWfFormService formService;
    private final IProcessCategoryService categoryService;
    private final WorkflowDefinitionConfigService definitionConfigService;

    public WorkflowDesignerViewVO getDesignerView(String definitionId, String formId) {
        ProcessDefinitionVO definitionVO = null;
        FormDefinitionVO boundFormVO = null;
        List<FieldPermissionVO> fieldPermissions = Collections.emptyList();

        if (StringUtils.hasText(definitionId) && !"new".equalsIgnoreCase(definitionId)) {
            WfProcessDefinition definition = definitionService.getProcessDefinition(definitionId);
            definitionVO = ProcessDefinitionVO.from(definition);
            fieldPermissions = definitionConfigService.fieldPermissions(definitionId);
            if (StringUtils.hasText(definition.getFormId())) {
                try {
                    boundFormVO = FormDefinitionVO.from(formService.getFormDefinition(definition.getFormId()));
                } catch (RuntimeException ignored) {
                    boundFormVO = null;
                }
            }
        } else if (StringUtils.hasText(formId)) {
            try {
                boundFormVO = FormDefinitionVO.from(formService.getFormDefinition(formId));
            } catch (RuntimeException ignored) {
                boundFormVO = null;
            }
        }

        List<ProcessCategoryVO> categories = categoryService.listCategoryTree();
        PageQuery formQuery = new PageQuery();
        formQuery.setPageNum(1);
        formQuery.setPageSize(200);
        PageResult<WfFormDefinition> formsPage = formService.listFormDefinitions(formQuery);
        List<FormDefinitionVO> availableForms = formsPage != null && formsPage.getItems() != null
                ? formsPage.getItems().stream().map(FormDefinitionVO::from).toList()
                : Collections.emptyList();

        return WorkflowDesignerViewVO.builder()
                .definition(definitionVO)
                .boundForm(boundFormVO)
                .fieldPermissions(fieldPermissions)
                .categories(categories)
                .availableForms(availableForms)
                .build();
    }

    @Transactional(rollbackFor = Exception.class)
    public WorkflowDesignerSaveResultVO saveDesigner(WorkflowDesignerSaveDTO request) {
        if (request == null || request.getDefinition() == null) {
            throw WorkflowException.validationError("缺少流程定义配置");
        }
        R<WorkflowActionResultVO> saveResp = definitionService.saveProcessDefinition(request.getDefinition().toEntity());
        if (saveResp == null || !saveResp.isSuccess() || saveResp.getData() == null) {
            throw WorkflowException.invalidState(saveResp != null && StringUtils.hasText(saveResp.getMsg())
                    ? saveResp.getMsg() : "保存流程定义失败");
        }
        WorkflowActionResultVO saved = saveResp.getData();
        String savedDefinitionId = saved.getId();
        int permissionCount = 0;
        if (request.getFieldPermissions() != null) {
            definitionConfigService.saveFieldPermissions(savedDefinitionId, request.getFieldPermissions());
            permissionCount = request.getFieldPermissions().size();
        }
        boolean deployed = false;
        if (request.isDeployImmediately()) {
            R<Void> deployResp = definitionService.deployProcessDefinition(savedDefinitionId);
            if (deployResp == null || !deployResp.isSuccess()) {
                throw WorkflowException.invalidState(deployResp != null && StringUtils.hasText(deployResp.getMsg())
                        ? deployResp.getMsg() : "流程保存成功但发布失败");
            }
            deployed = true;
        }
        return WorkflowDesignerSaveResultVO.builder()
                .definitionId(savedDefinitionId)
                .processKey(saved.getProcessKey())
                .version(saved.getVersion())
                .deployed(deployed)
                .savedPermissionCount(permissionCount)
                .build();
    }
}
