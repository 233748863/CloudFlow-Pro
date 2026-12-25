package com.cloudflow.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaCheckRole;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.workflow.domain.dto.HotUpdateRequest;
import com.cloudflow.workflow.domain.dto.HotUpdateResult;
import com.cloudflow.workflow.domain.vo.HotUpdateRecordVO;
import com.cloudflow.workflow.service.IHotUpdateService;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/hot-update")
public class HotUpdateController {

    @Autowired
    private IHotUpdateService hotUpdateService;

    @PostMapping("/analyze")
    @RepeatSubmit.Disabled
    @SaCheckPermission("workflow:definition:view")
    public R<HotUpdateResult> analyze(@RequestBody HotUpdateRequest request) {
        request.setDryRun(true);
        return R.ok(hotUpdateService.analyzeOrExecute(request));
    }

    @PostMapping("/prepare")
    @RepeatSubmit
    @SaCheckRole("admin")
    public R<HotUpdateResult> prepare(@RequestBody HotUpdateRequest request) {
        return R.ok(hotUpdateService.prepareExecute(request));
    }

    @PostMapping("/execute")
    @RepeatSubmit
    @SaCheckRole("admin")
    public R<HotUpdateResult> execute(@RequestBody HotUpdateRequest request) {
        request.setDryRun(false);
        return R.ok(hotUpdateService.analyzeOrExecute(request));
    }

    @GetMapping("/history")
    @SaCheckPermission("workflow:definition:view")
    public R<List<HotUpdateRecordVO>> history(@RequestParam String processKey) {
        List<HotUpdateRecordVO> records = hotUpdateService.getHistory(processKey).stream()
                .map(HotUpdateRecordVO::from)
                .toList();
        return R.ok(records);
    }
}
