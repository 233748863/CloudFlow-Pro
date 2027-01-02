package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.service.HrOkrLmsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * HR 三层 OKR 目标管理与 LMS 在线学习考试控制器。
 */
@RestController
@RequiredArgsConstructor
public class HrOkrLmsController {

    private final HrOkrLmsService okrLmsService;

    @GetMapping("/okr/tree")
    @SaCheckPermission("hr:performance:list")
    public R<List<HrOkrLmsService.ObjectiveNodeVO>> okrTree(
            @RequestParam(required = false) String cycleName,
            @RequestParam(required = false) String levelType) {
        return R.ok(okrLmsService.getOkrTree(cycleName, levelType));
    }

    @PostMapping("/okr/objectives")
    @RepeatSubmit
    @SysLog("创建OKR目标")
    @SaCheckPermission("hr:performance:edit")
    public R<HrOkrLmsService.ObjectiveNodeVO> createObjective(@RequestBody HrOkrLmsService.ObjectiveCreateRequest req) {
        return R.ok(okrLmsService.createObjective(req));
    }

    @PostMapping("/okr/objectives/{objectiveId}/key-results")
    @RepeatSubmit
    @SysLog("新增OKR关键结果")
    @SaCheckPermission("hr:performance:edit")
    public R<HrOkrLmsService.KrVO> addKeyResult(
            @PathVariable("objectiveId") Long objectiveId,
            @RequestBody HrOkrLmsService.KrCreateRequest req) {
        return R.ok(okrLmsService.addKeyResult(objectiveId, req));
    }

    @PostMapping("/okr/key-results/{krId}/checkin")
    @RepeatSubmit
    @SysLog("OKR关键结果进展打卡")
    @SaCheckPermission("hr:performance:edit")
    public R<HrOkrLmsService.KrVO> checkinKr(
            @PathVariable("krId") Long krId,
            @RequestBody HrOkrLmsService.KrCheckinRequest req) {
        return R.ok(okrLmsService.checkinKeyResult(krId, req));
    }

    @GetMapping("/lms/courses")
    @SaCheckPermission("hr:training:list")
    public R<List<HrOkrLmsService.CourseVO>> listCourses(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status) {
        return R.ok(okrLmsService.listCourses(category, status));
    }

    @PostMapping("/lms/courses")
    @RepeatSubmit
    @SysLog("发布LMS课程与题库")
    @SaCheckPermission("hr:training:edit")
    public R<HrOkrLmsService.CourseVO> createCourse(@RequestBody HrOkrLmsService.CourseCreateRequest req) {
        return R.ok(okrLmsService.createCourse(req));
    }

    @GetMapping("/lms/enrollments/mine")
    @SaCheckPermission("hr:training:list")
    public R<List<HrOkrLmsService.EnrollmentVO>> myEnrollments() {
        return R.ok(okrLmsService.listMyEnrollments());
    }

    @PostMapping("/lms/courses/{courseId}/progress")
    @RepeatSubmit
    @SysLog("更新LMS学习进度")
    @SaCheckPermission("hr:training:list")
    public R<HrOkrLmsService.EnrollmentVO> updateProgress(
            @PathVariable("courseId") Long courseId,
            @RequestBody ProgressPayload body) {
        return R.ok(okrLmsService.enrollAndUpdateProgress(courseId, body == null ? 0 : body.progressPct()));
    }

    @PostMapping("/lms/courses/{courseId}/exam/submit")
    @RepeatSubmit
    @SysLog("提交LMS随堂考试")
    @SaCheckPermission("hr:training:list")
    public R<HrOkrLmsService.ExamGradeResultVO> submitExam(
            @PathVariable("courseId") Long courseId,
            @RequestBody HrOkrLmsService.ExamSubmitRequest req) {
        return R.ok(okrLmsService.submitExam(courseId, req));
    }

    public record ProgressPayload(Integer progressPct) { }
}
