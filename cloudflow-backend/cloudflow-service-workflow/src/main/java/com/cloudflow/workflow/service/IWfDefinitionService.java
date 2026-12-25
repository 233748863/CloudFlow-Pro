package com.cloudflow.workflow.service;

import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.domain.WfProcessDefinition;
import com.cloudflow.workflow.domain.vo.FlowchartVO;
import com.cloudflow.workflow.domain.vo.StartableDefinitionVO;
import com.cloudflow.workflow.domain.vo.WorkflowActionResultVO;

/**
 * 流程定义管理服务接口。
 */
public interface IWfDefinitionService {

    R<WorkflowActionResultVO> saveProcessDefinition(WfProcessDefinition definition);

    R<Void> deployProcessDefinition(String definitionId);

    R<String> deleteProcessDefinition(String definitionId);

    WfProcessDefinition getProcessDefinition(String definitionId);

    PageResult<WfProcessDefinition> listProcessDefinitions(PageQuery pageQuery);

    PageResult<StartableDefinitionVO> listStartableDefinitions(PageQuery pageQuery);

    FlowchartVO getFlowchartStructure(String definitionId);
}
