package com.cloudflow.workflow.service;

import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.domain.WfFormDefinition;
import com.cloudflow.workflow.domain.vo.FormDefinitionVO;

/**
 * 表单定义管理服务接口。
 */
public interface IWfFormService {

    R<FormDefinitionVO> saveFormDefinition(WfFormDefinition definition);

    WfFormDefinition getFormDefinition(String formId);

    PageResult<WfFormDefinition> listFormDefinitions(PageQuery pageQuery);
}
