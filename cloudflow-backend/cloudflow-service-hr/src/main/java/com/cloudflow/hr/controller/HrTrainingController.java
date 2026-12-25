package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.web.MapConverters;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.HrExamPaperPayload;
import com.cloudflow.hr.domain.dto.HrExamQuestionBankPayload;
import com.cloudflow.hr.domain.dto.HrTrainingCategoryPayload;
import com.cloudflow.hr.domain.dto.HrTrainingCertificateTemplatePayload;
import com.cloudflow.hr.domain.dto.HrTrainingCoursePayload;
import com.cloudflow.hr.domain.dto.HrTrainingInstructorPayload;
import com.cloudflow.hr.domain.dto.HrTrainingPlanPayload;
import com.cloudflow.hr.domain.dto.HrTrainingSessionPayload;
import com.cloudflow.hr.domain.dto.training.HrExamAnswerDTO;
import com.cloudflow.hr.domain.dto.training.HrExamAttemptGradeDTO;
import com.cloudflow.hr.domain.dto.training.HrExamAttemptStartDTO;
import com.cloudflow.hr.domain.dto.training.HrExamAttemptSubmitDTO;
import com.cloudflow.hr.domain.dto.training.HrTrainingCertificateIssueDTO;
import com.cloudflow.hr.domain.dto.training.HrTrainingCertificateRevokeDTO;
import com.cloudflow.hr.domain.dto.training.HrTrainingCommonQueryDTO;
import com.cloudflow.hr.domain.dto.training.HrTrainingEnrollDTO;
import com.cloudflow.hr.domain.dto.training.HrTrainingEnrollmentCompleteDTO;
import com.cloudflow.hr.domain.vo.training.HrExamAttemptStartVO;
import com.cloudflow.hr.domain.vo.training.HrExamAttemptSubmitVO;
import com.cloudflow.hr.domain.vo.training.HrExamAttemptVO;
import com.cloudflow.hr.domain.vo.training.HrExamPaperVO;
import com.cloudflow.hr.domain.vo.training.HrExamQuestionBankVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingArchiveVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingCategoryVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingCertificateTemplateVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingCertificateVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingCourseVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingEnrollmentVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingInstructorVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingPlanVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingSessionStatusVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingSessionVO;
import com.cloudflow.hr.service.HrDocumentDownloadService;
import com.cloudflow.hr.service.HrTrainingResourceService;
import com.cloudflow.hr.service.IHrExamService;
import com.cloudflow.hr.service.IHrTrainingArchiveService;
import com.cloudflow.hr.service.IHrTrainingCertificateService;
import com.cloudflow.hr.service.IHrTrainingEnrollmentService;
import com.cloudflow.hr.service.IHrTrainingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 培训全链路统一控制器：计划、分类、讲师、课程、班次、报名、题库、试卷、作答、证书与培训档案。
 */
@RestController
@RequestMapping("/training")
@RequiredArgsConstructor
public class HrTrainingController {

    private final HrTrainingResourceService resourceService;
    private final IHrTrainingService trainingService;
    private final IHrTrainingEnrollmentService enrollmentService;
    private final IHrExamService examService;
    private final IHrTrainingCertificateService certificateService;
    private final IHrTrainingArchiveService archiveService;
    private final HrDocumentDownloadService documentDownloads;
    private final ObjectMapper objectMapper;

    // ==================== 培训计划 ====================

    @GetMapping("/plans")
    @SaCheckPermission("hr:training:plan:list")
    public R<PageResult<HrTrainingPlanVO>> listPlans(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.pagePlans(query));
    }

    @GetMapping("/plans/{id}")
    @SaCheckPermission("hr:training:plan:list")
    public R<HrTrainingPlanVO> getPlan(@PathVariable Long id) {
        return R.ok(resourceService.getPlan(id));
    }

    @SysLog("新增HR培训计划")
    @RepeatSubmit
    @PostMapping("/plans")
    @SaCheckPermission("hr:training:plan:add")
    public R<Long> createPlan(@RequestBody HrTrainingPlanPayload payload) {
        return R.ok(resourceService.createPlan(payload));
    }

    @SysLog("修改HR培训计划")
    @PutMapping("/plans/{id}")
    @SaCheckPermission("hr:training:plan:edit")
    public R<Void> updatePlan(@PathVariable Long id, @RequestBody HrTrainingPlanPayload payload) {
        resourceService.updatePlan(id, payload);
        return R.ok();
    }

    @SysLog("删除HR培训计划")
    @DeleteMapping("/plans/{id}")
    @SaCheckPermission("hr:training:plan:remove")
    public R<Void> deletePlan(@PathVariable Long id) {
        resourceService.deletePlan(id);
        return R.ok();
    }

    @SysLog("HR培训计划状态变更")
    @RepeatSubmit
    @PostMapping("/plans/{id}/{action}")
    @SaCheckPermission("hr:training:plan:edit")
    public R<Void> changePlanStatus(@PathVariable Long id, @PathVariable String action) {
        resourceService.changePlanStatus(id, action);
        return R.ok();
    }

    // ==================== 培训分类 ====================

    @GetMapping("/categories")
    @SaCheckPermission("hr:training:course:list")
    public R<List<HrTrainingCategoryVO>> listCategories(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.listCategories(query));
    }

    @SysLog("新增HR培训分类")
    @RepeatSubmit
    @PostMapping("/categories")
    @SaCheckPermission("hr:training:course:add")
    public R<Long> createCategory(@RequestBody HrTrainingCategoryPayload payload) {
        return R.ok(resourceService.createCategory(payload));
    }

    @SysLog("修改HR培训分类")
    @PutMapping("/categories/{id}")
    @SaCheckPermission("hr:training:course:edit")
    public R<Void> updateCategory(@PathVariable Long id, @RequestBody HrTrainingCategoryPayload payload) {
        resourceService.updateCategory(id, payload);
        return R.ok();
    }

    @SysLog("删除HR培训分类")
    @DeleteMapping("/categories/{id}")
    @SaCheckPermission("hr:training:course:remove")
    public R<Void> deleteCategory(@PathVariable Long id) {
        resourceService.deleteCategory(id);
        return R.ok();
    }

    // ==================== 培训讲师 ====================

    @GetMapping("/instructors")
    @SaCheckPermission("hr:training:course:list")
    public R<PageResult<HrTrainingInstructorVO>> listInstructors(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.pageInstructors(query));
    }

    @SysLog("新增HR培训讲师")
    @RepeatSubmit
    @PostMapping("/instructors")
    @SaCheckPermission("hr:training:course:add")
    public R<Long> createInstructor(@RequestBody HrTrainingInstructorPayload payload) {
        return R.ok(resourceService.createInstructor(payload));
    }

    @SysLog("修改HR培训讲师")
    @PutMapping("/instructors/{id}")
    @SaCheckPermission("hr:training:course:edit")
    public R<Void> updateInstructor(@PathVariable Long id, @RequestBody HrTrainingInstructorPayload payload) {
        resourceService.updateInstructor(id, payload);
        return R.ok();
    }

    @SysLog("删除HR培训讲师")
    @DeleteMapping("/instructors/{id}")
    @SaCheckPermission("hr:training:course:remove")
    public R<Void> deleteInstructor(@PathVariable Long id) {
        resourceService.deleteInstructor(id);
        return R.ok();
    }

    // ==================== 培训课程 ====================

    @GetMapping("/courses")
    @SaCheckPermission("hr:training:course:list")
    public R<PageResult<HrTrainingCourseVO>> listCourses(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.pageCourses(query));
    }

    @GetMapping("/courses/{id}")
    @SaCheckPermission("hr:training:course:list")
    public R<HrTrainingCourseVO> getCourse(@PathVariable Long id) {
        return R.ok(resourceService.getCourse(id));
    }

    @SysLog("新增HR培训课程")
    @RepeatSubmit
    @PostMapping("/courses")
    @SaCheckPermission("hr:training:course:add")
    public R<Long> createCourse(@RequestBody HrTrainingCoursePayload payload) {
        return R.ok(resourceService.createCourse(payload));
    }

    @SysLog("修改HR培训课程")
    @PutMapping("/courses/{id}")
    @SaCheckPermission("hr:training:course:edit")
    public R<Void> updateCourse(@PathVariable Long id, @RequestBody HrTrainingCoursePayload payload) {
        resourceService.updateCourse(id, payload);
        return R.ok();
    }

    @SysLog("删除HR培训课程")
    @DeleteMapping("/courses/{id}")
    @SaCheckPermission("hr:training:course:remove")
    public R<Void> deleteCourse(@PathVariable Long id) {
        resourceService.deleteCourse(id);
        return R.ok();
    }

    // ==================== 培训班次 ====================

    @GetMapping("/sessions")
    @SaCheckPermission("hr:training:session:list")
    public R<PageResult<HrTrainingSessionVO>> listSessions(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.pageSessions(query));
    }

    @GetMapping("/sessions/{id}")
    @SaCheckPermission("hr:training:session:list")
    public R<HrTrainingSessionVO> getSession(@PathVariable Long id) {
        return R.ok(resourceService.getSession(id));
    }

    @SysLog("新建HR培训班次")
    @RepeatSubmit
    @PostMapping("/sessions")
    @SaCheckPermission("hr:training:session:add")
    public R<Long> createSession(@RequestBody HrTrainingSessionPayload payload) {
        return R.ok(trainingService.createSession(payload));
    }

    @SysLog("修改HR培训班次")
    @PutMapping("/sessions/{id}")
    @SaCheckPermission("hr:training:session:edit")
    public R<Void> updateSession(@PathVariable Long id, @RequestBody HrTrainingSessionPayload payload) {
        resourceService.updateSession(id, payload);
        return R.ok();
    }

    @SysLog("删除HR培训班次")
    @DeleteMapping("/sessions/{id}")
    @SaCheckPermission("hr:training:session:remove")
    public R<Void> deleteSession(@PathVariable Long id) {
        resourceService.deleteSession(id);
        return R.ok();
    }

    @SysLog("HR培训班次状态变更")
    @RepeatSubmit
    @PostMapping("/sessions/{id}/{action}")
    @SaCheckPermission("hr:training:session:edit")
    public R<HrTrainingSessionStatusVO> changeSessionStatus(@PathVariable Long id, @PathVariable String action) {
        return R.ok(new HrTrainingSessionStatusVO(trainingService.changeSessionStatus(id, action)));
    }

    // ==================== 培训报名 ====================

    @GetMapping("/enrollments")
    @SaCheckPermission("hr:training:enroll:list")
    public R<PageResult<HrTrainingEnrollmentVO>> listEnrollments(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.pageEnrollments(query, false));
    }

    @GetMapping("/enrollments/mine")
    @SaCheckPermission("hr:training:enroll:list")
    public R<PageResult<HrTrainingEnrollmentVO>> myEnrollments(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.pageEnrollments(query, true));
    }

    @SysLog("发起HR培训报名")
    @RepeatSubmit
    @PostMapping("/enrollments")
    @SaCheckPermission("hr:training:enroll:add")
    public R<Long> enroll(@Validated @RequestBody HrTrainingEnrollDTO dto) {
        return R.ok(enrollmentService.enroll(dto.getSessionId(), dto.getEnrollType(), dto.getComment()));
    }

    @SysLog("HR培训签到")
    @RepeatSubmit
    @PostMapping("/enrollments/{id}/check-in")
    @SaCheckPermission("hr:training:enroll:edit")
    public R<Void> checkIn(@PathVariable Long id) {
        enrollmentService.checkIn(id);
        return R.ok();
    }

    @SysLog("HR培训结业登记")
    @RepeatSubmit
    @PostMapping("/enrollments/{id}/complete")
    @SaCheckPermission("hr:training:enroll:edit")
    public R<Void> completeEnrollment(@PathVariable Long id,
                                      @Validated @RequestBody HrTrainingEnrollmentCompleteDTO dto) {
        enrollmentService.complete(id, dto.getCompletionStatus(), dto.getScore(), dto.getComment());
        return R.ok();
    }

    @SysLog("撤销HR培训报名")
    @RepeatSubmit
    @PostMapping("/enrollments/{id}/cancel")
    @SaCheckPermission("hr:training:enroll:edit")
    public R<Void> cancelEnrollment(@PathVariable Long id) {
        enrollmentService.cancel(id);
        return R.ok();
    }

    // ==================== 题库 / 试卷 / 作答 ====================

    @GetMapping("/questions")
    @SaCheckPermission("hr:training:exam:list")
    public R<PageResult<HrExamQuestionBankVO>> listQuestions(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.pageQuestions(query));
    }

    @GetMapping("/questions/{id}")
    @SaCheckPermission("hr:training:exam:list")
    public R<HrExamQuestionBankVO> getQuestion(@PathVariable Long id) {
        return R.ok(resourceService.getQuestion(id));
    }

    @SysLog("新增HR考试题目")
    @RepeatSubmit
    @PostMapping("/questions")
    @SaCheckPermission("hr:training:exam:add")
    public R<Long> createQuestion(@RequestBody HrExamQuestionBankPayload payload) {
        return R.ok(resourceService.createQuestion(payload));
    }

    @SysLog("修改HR考试题目")
    @PutMapping("/questions/{id}")
    @SaCheckPermission("hr:training:exam:edit")
    public R<Void> updateQuestion(@PathVariable Long id, @RequestBody HrExamQuestionBankPayload payload) {
        resourceService.updateQuestion(id, payload);
        return R.ok();
    }

    @SysLog("删除HR考试题目")
    @DeleteMapping("/questions/{id}")
    @SaCheckPermission("hr:training:exam:remove")
    public R<Void> deleteQuestion(@PathVariable Long id) {
        resourceService.deleteQuestion(id);
        return R.ok();
    }

    @GetMapping("/papers")
    @SaCheckPermission("hr:training:exam:list")
    public R<PageResult<HrExamPaperVO>> listPapers(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.pagePapers(query));
    }

    @GetMapping("/papers/{id}")
    @SaCheckPermission("hr:training:exam:list")
    public R<HrExamPaperVO> getPaper(@PathVariable Long id) {
        return R.ok(resourceService.getPaper(id));
    }

    @SysLog("保存HR考试试卷")
    @RepeatSubmit
    @PostMapping("/papers")
    @SaCheckPermission("hr:training:exam:add")
    public R<Long> savePaper(@RequestBody HrExamPaperPayload payload) {
        return R.ok(examService.savePaper(payload));
    }

    @SysLog("修改HR考试试卷")
    @PutMapping("/papers/{id}")
    @SaCheckPermission("hr:training:exam:edit")
    public R<Long> updatePaper(@PathVariable Long id, @RequestBody HrExamPaperPayload payload) {
        payload.setId(id);
        return R.ok(examService.savePaper(payload));
    }

    @SysLog("删除HR考试试卷")
    @DeleteMapping("/papers/{id}")
    @SaCheckPermission("hr:training:exam:remove")
    public R<Void> deletePaper(@PathVariable Long id) {
        resourceService.deletePaper(id);
        return R.ok();
    }

    @SysLog("HR考试开始作答")
    @RepeatSubmit
    @PostMapping("/papers/{id}/attempts")
    @SaCheckPermission("hr:training:exam:submit")
    public R<HrExamAttemptStartVO> startAttempt(@PathVariable Long id,
                                                @RequestBody(required = false) HrExamAttemptStartDTO dto) {
        Long sessionId = dto == null ? null : dto.getSessionId();
        Long attemptId = examService.startAttempt(id, sessionId);
        return R.ok(new HrExamAttemptStartVO(attemptId));
    }

    @GetMapping("/attempts")
    @SaCheckPermission("hr:training:exam:list")
    public R<PageResult<HrExamAttemptVO>> listAttempts(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.pageAttempts(query, false));
    }

    @GetMapping("/attempts/mine")
    @SaCheckPermission("hr:training:exam:submit")
    public R<PageResult<HrExamAttemptVO>> myAttempts(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.pageAttempts(query, true));
    }

    @GetMapping("/attempts/{id}")
    @SaCheckPermission("hr:training:exam:list")
    public R<HrExamAttemptVO> getAttempt(@PathVariable Long id) {
        return R.ok(resourceService.getAttempt(id));
    }

    @SysLog("HR考试提交答卷")
    @RepeatSubmit
    @PostMapping("/attempts/{id}/submit")
    @SaCheckPermission("hr:training:exam:submit")
    public R<HrExamAttemptSubmitVO> submitAttempt(@PathVariable Long id,
                                                  @Validated @RequestBody(required = false) HrExamAttemptSubmitDTO dto) {
        List<HrExamAnswerDTO> answers = (dto == null || dto.getAnswers() == null)
                ? List.of()
                : dto.getAnswers();
        return R.ok(examService.submit(id, answers));
    }

    @SysLog("HR考试主观题批改")
    @RepeatSubmit
    @PostMapping("/attempts/{id}/grade")
    @SaCheckPermission("hr:training:exam:grade")
    public R<Void> gradeAttempt(@PathVariable Long id, @Validated @RequestBody HrExamAttemptGradeDTO dto) {
        examService.grade(id, dto.getScore(), dto.getPassFlag(), dto.getComment());
        return R.ok();
    }

    // ==================== 培训证书与模板 ====================

    @GetMapping("/certificates")
    @SaCheckPermission("hr:training:cert:list")
    public R<PageResult<HrTrainingCertificateVO>> listCertificates(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.pageCertificates(query, false));
    }

    @GetMapping("/certificates/mine")
    @SaCheckPermission("hr:training:cert:list")
    public R<PageResult<HrTrainingCertificateVO>> myCertificates(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.pageCertificates(query, true));
    }

    @GetMapping("/certificates/{id}")
    @SaCheckPermission("hr:training:cert:list")
    public R<HrTrainingCertificateVO> getCertificate(@PathVariable Long id) {
        return R.ok(resourceService.getCertificate(id));
    }

    @SysLog("颁发HR培训证书")
    @RepeatSubmit
    @PostMapping("/certificates/issue")
    @SaCheckPermission("hr:training:cert:issue")
    public R<Long> issueCertificate(@Validated @RequestBody HrTrainingCertificateIssueDTO dto) {
        return R.ok(certificateService.issue(dto.getEmployeeId(), dto.getCourseId(),
                dto.getSessionId(), dto.getTemplateId()));
    }

    @SysLog("撤销HR培训证书")
    @RepeatSubmit
    @PostMapping("/certificates/{id}/revoke")
    @SaCheckPermission("hr:training:cert:issue")
    public R<Void> revokeCertificate(@PathVariable Long id,
                                     @RequestBody(required = false) HrTrainingCertificateRevokeDTO dto) {
        certificateService.revoke(id, dto == null ? null : dto.getReason());
        return R.ok();
    }

    @SysLog("重新渲染HR培训证书PDF")
    @RepeatSubmit
    @PostMapping("/certificates/{id}/regenerate")
    @SaCheckPermission("hr:training:cert:issue")
    public R<Void> regenerateCertificate(@PathVariable Long id) {
        certificateService.regeneratePdf(id);
        return R.ok();
    }

    @GetMapping("/certificates/{id}/pdf")
    @SaCheckPermission("hr:training:cert:list")
    public ResponseEntity<byte[]> downloadCertificate(@PathVariable Long id) {
        return documentDownloads.trainingContent(id, null);
    }

    @GetMapping("/certificate-templates")
    @SaCheckPermission("hr:training:cert:list")
    public R<List<HrTrainingCertificateTemplateVO>> listCertificateTemplates(@Validated @ModelAttribute HrTrainingCommonQueryDTO query) {
        return R.ok(resourceService.listCertificateTemplates(query));
    }

    @SysLog("新增培训证书模板")
    @RepeatSubmit
    @PostMapping("/certificate-templates")
    @SaCheckPermission("hr:training:cert:issue")
    public R<Long> createCertificateTemplate(@RequestBody HrTrainingCertificateTemplatePayload payload) {
        return R.ok(resourceService.createCertificateTemplate(payload));
    }

    @SysLog("修改培训证书模板")
    @PutMapping("/certificate-templates/{id}")
    @SaCheckPermission("hr:training:cert:issue")
    public R<Void> updateCertificateTemplate(@PathVariable Long id,
                                             @RequestBody HrTrainingCertificateTemplatePayload payload) {
        resourceService.updateCertificateTemplate(id, payload);
        return R.ok();
    }

    @SysLog("删除培训证书模板")
    @DeleteMapping("/certificate-templates/{id}")
    @SaCheckPermission("hr:training:cert:issue")
    public R<Void> deleteCertificateTemplate(@PathVariable Long id) {
        resourceService.deleteCertificateTemplate(id);
        return R.ok();
    }

    // ==================== 培训档案 ====================

    @GetMapping("/archive/mine")
    @SaCheckPermission("hr:training:archive:view")
    public R<HrTrainingArchiveVO> myArchive() {
        return R.ok(MapConverters.toVO(archiveService.mine(), HrTrainingArchiveVO.class, objectMapper));
    }

    @GetMapping("/archive/employees/{employeeId}")
    @SaCheckPermission("hr:training:archive:view")
    public R<HrTrainingArchiveVO> employeeArchive(@PathVariable Long employeeId) {
        return R.ok(MapConverters.toVO(archiveService.forEmployee(employeeId), HrTrainingArchiveVO.class, objectMapper));
    }
}
