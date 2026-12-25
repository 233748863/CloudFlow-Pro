package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.HrGrievanceAction;
import com.cloudflow.hr.domain.dto.HrGrievanceQuery;
import com.cloudflow.hr.domain.vo.grievance.HrGrievanceDetailVO;
import com.cloudflow.hr.domain.vo.grievance.HrGrievanceHandlerVO;
import com.cloudflow.hr.domain.vo.grievance.HrGrievanceStatisticsVO;
import com.cloudflow.hr.domain.vo.grievance.HrGrievanceUploadVO;
import com.cloudflow.hr.domain.vo.grievance.HrGrievanceVO;
import com.cloudflow.hr.service.HrGrievanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * HR 员工申诉管理 Controller（单类单文件，全强类型 VO）。
 */
@RestController
@RequestMapping("/grievances")
@RequiredArgsConstructor
public class HrGrievanceController {

    private final HrGrievanceService grievanceService;

    @GetMapping
    @SaCheckPermission("hr:grievance:manage:list")
    public R<PageResult<HrGrievanceVO>> page(@ModelAttribute HrGrievanceQuery query) {
        return R.ok(grievanceService.page(query, false));
    }

    @GetMapping("/statistics")
    @SaCheckPermission("hr:grievance:manage:list")
    public R<HrGrievanceStatisticsVO> statistics(@ModelAttribute HrGrievanceQuery query) {
        return R.ok(grievanceService.statistics(query));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("hr:grievance:manage:list")
    public R<HrGrievanceDetailVO> get(@PathVariable Long id) {
        return R.ok(grievanceService.detail(id, false));
    }

    @GetMapping("/{id}/handlers")
    @SaCheckPermission("hr:grievance:manage:handle")
    public R<List<HrGrievanceHandlerVO>> handlers(@PathVariable Long id) {
        return R.ok(grievanceService.handlers(id));
    }

    @SysLog(value = "处理员工申诉", logParams = false)
    @RepeatSubmit
    @PostMapping("/{id}/{action}")
    @SaCheckPermission("hr:grievance:manage:handle")
    public R<Void> action(@PathVariable Long id,
                          @PathVariable String action,
                          @Validated @RequestBody HrGrievanceAction request) {
        grievanceService.action(id, action, request, false);
        return R.ok();
    }

    @SysLog(value = "上传申诉附件", logParams = false)
    @RepeatSubmit
    @PostMapping("/files")
    @SaCheckPermission("hr:grievance:manage:handle")
    public R<HrGrievanceUploadVO> upload(@RequestParam("file") MultipartFile file) {
        return R.ok(grievanceService.upload(file, false));
    }

    @GetMapping("/{id}/files/{fileId}")
    @SaCheckPermission("hr:grievance:manage:list")
    public ResponseEntity<byte[]> download(@PathVariable Long id, @PathVariable Long fileId) {
        return grievanceService.download(id, fileId, false);
    }
}
