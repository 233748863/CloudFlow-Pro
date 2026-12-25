package com.cloudflow.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.workflow.callback.CallbackDlqReplayer;
import com.cloudflow.workflow.domain.WfCallbackDeadLetter;
import com.cloudflow.workflow.domain.vo.CallbackDeadLetterVO;
import com.cloudflow.workflow.mapper.WfCallbackDeadLetterMapper;
import com.cloudflow.workflow.service.WorkflowTriggerService;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/wf/callback/dlq")
@RequiredArgsConstructor
@SaCheckPermission("workflow:callback:admin")
public class CallbackDlqAdminController {

    private final WfCallbackDeadLetterMapper deadLetterMapper;
    private final CallbackDlqReplayer dlqReplayer;

    @GetMapping("/list")
    public R<PageResult<CallbackDeadLetterVO>> list(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long tenantId) {
        LambdaQueryWrapper<WfCallbackDeadLetter> q = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) {
            q.eq(WfCallbackDeadLetter::getStatus, status);
        }
        if (tenantId != null) {
            q.eq(WfCallbackDeadLetter::getTenantId, tenantId);
        }
        q.orderByDesc(WfCallbackDeadLetter::getId);
        Page<WfCallbackDeadLetter> result = deadLetterMapper.selectPage(new Page<>(current, size), q);
        List<CallbackDeadLetterVO> items = result.getRecords().stream()
                .map(entry -> {
                    CallbackDeadLetterVO vo = CallbackDeadLetterVO.from(entry);
                    if (WorkflowTriggerService.BUSINESS_TYPE.equals(vo.getBusinessType())) {
                        vo.setPayloadJson("{\"request_cipher\":\"****\"}");
                    }
                    return vo;
                })
                .toList();
        return R.ok(PageResult.of(items, result.getTotal(), (int) current, (int) size));
    }

    @RepeatSubmit
    @PostMapping("/{id}/replay")
    @SysLog("重放工作流死信")
    public R<Void> replay(@PathVariable Long id) {
        WfCallbackDeadLetter dlq = deadLetterMapper.selectById(id);
        if (dlq == null) {
            return R.fail("死信记录不存在");
        }
        dlqReplayer.replay(dlq);
        return R.ok();
    }

    @RepeatSubmit
    @PostMapping("/{id}/ignore")
    @SysLog("忽略工作流死信")
    public R<Void> ignore(@PathVariable Long id) {
        WfCallbackDeadLetter dlq = deadLetterMapper.selectById(id);
        if (dlq == null) {
            return R.fail("死信记录不存在");
        }
        dlq.setStatus("IGNORED");
        dlq.setUpdateTime(LocalDateTime.now());
        deadLetterMapper.updateById(dlq);
        return R.ok();
    }
}
