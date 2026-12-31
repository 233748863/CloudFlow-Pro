package com.cloudflow.workflow.inner;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.security.im.ImTaskCallbacks;
import com.cloudflow.common.security.im.ImTaskTodos;
import com.cloudflow.workflow.service.integration.WorkflowImIntegrationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 企业微信/钉钉/飞书 IM 待办扫描、权限投影、状态核对与交互审批回调内部控制器。
 */
@RestController
@RequestMapping("/inner/workflow")
@RequiredArgsConstructor
public class WorkflowImController {

    private final WorkflowImIntegrationService imService;

    @PostMapping("/im-todo/scan")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "企业通信待办扫描", logParams = false)
    public R<ImTaskTodos.Page> scan(@RequestBody ImTaskTodos.Scan request) {
        return R.ok(imService.scan(request));
    }

    @PostMapping("/im-todo/project")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "企业通信待办权限投影", logParams = false)
    public R<ImTaskTodos.Projection> project(@RequestBody ImTaskTodos.Request request) {
        return R.ok(imService.project(request));
    }

    @PostMapping("/im-todo/status")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "企业通信待办状态核对", logParams = false)
    public R<ImTaskTodos.Status> status(@RequestBody ImTaskTodos.Request request) {
        return R.ok(imService.status(request));
    }

    @PostMapping("/im-callback/complete")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    @SysLog(value = "企业通信待办处理", logParams = false)
    public R<ImTaskCallbacks.Outcome> complete(@RequestBody ImTaskCallbacks.Request request) {
        return R.ok(imService.complete(request));
    }
}
