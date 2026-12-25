package com.cloudflow.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.workflow.domain.WfProcessCopy;
import com.cloudflow.workflow.domain.dto.BatchCopyReadRequest;
import com.cloudflow.workflow.domain.dto.WorkflowFilterPageQuery;
import com.cloudflow.workflow.domain.vo.ProcessCopyVO;
import com.cloudflow.workflow.service.IProcessCopyService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程抄送控制器。
 */
@RestController
@RequestMapping("/copy")
@RequiredArgsConstructor
public class ProcessCopyController {

    private final IProcessCopyService processCopyService;

    @GetMapping("/list")
    @SaCheckPermission("workflow:copy:list")
    public R<PageResult<ProcessCopyVO>> getMyCopyList(@ModelAttribute WorkflowFilterPageQuery pageQuery) {
        Long userId = UserContext.getUserId();
        PageResult<WfProcessCopy> page = processCopyService.getMyCopyList(userId, pageQuery);
        List<ProcessCopyVO> items = page.getItems().stream().map(ProcessCopyVO::from).toList();
        return R.ok(PageResult.of(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @GetMapping("/unread-count")
    @SaCheckPermission("workflow:copy:list")
    public R<Integer> getUnreadCount() {
        Long userId = UserContext.getUserId();
        return R.ok(processCopyService.getUnreadCount(userId));
    }

    @RepeatSubmit.Disabled
    @PostMapping("/read/{copyId}")
    @SaCheckPermission("workflow:copy:read")
    public R<Void> markAsRead(@PathVariable("copyId") Long copyId) {
        Long userId = UserContext.getUserId();
        processCopyService.markAsRead(copyId, userId);
        return R.ok();
    }

    @RepeatSubmit.Disabled
    @PostMapping("/batch-read")
    @SaCheckPermission("workflow:copy:read")
    public R<Void> batchMarkAsRead(@RequestBody BatchCopyReadRequest dto) {
        Long userId = UserContext.getUserId();
        processCopyService.batchMarkAsRead(dto.getCopyIds(), userId);
        return R.ok();
    }
}
