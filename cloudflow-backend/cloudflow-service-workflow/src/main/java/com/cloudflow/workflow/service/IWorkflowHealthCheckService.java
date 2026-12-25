package com.cloudflow.workflow.service;

import com.cloudflow.workflow.domain.vo.WorkflowHealthVO;

/**
 * 流程引擎健康检查服务接口。
 */
public interface IWorkflowHealthCheckService {

    /** 执行全面健康检查 */
    WorkflowHealthVO performHealthCheck();
}
