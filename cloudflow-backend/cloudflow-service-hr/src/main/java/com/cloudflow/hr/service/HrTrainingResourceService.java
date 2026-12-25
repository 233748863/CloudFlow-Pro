package com.cloudflow.hr.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.cloudflow.hr.domain.dto.HrExamQuestionBankPayload;
import com.cloudflow.hr.domain.dto.HrTrainingCategoryPayload;
import com.cloudflow.hr.domain.dto.HrTrainingCertificateTemplatePayload;
import com.cloudflow.hr.domain.dto.HrTrainingCoursePayload;
import com.cloudflow.hr.domain.dto.HrTrainingInstructorPayload;
import com.cloudflow.hr.domain.dto.HrTrainingPlanPayload;
import com.cloudflow.hr.domain.dto.HrTrainingSessionPayload;
import com.cloudflow.hr.domain.dto.training.HrTrainingCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrExamAttempt;
import com.cloudflow.hr.domain.entity.HrExamPaper;
import com.cloudflow.hr.domain.entity.HrExamQuestionBank;
import com.cloudflow.hr.domain.entity.HrTrainingCategory;
import com.cloudflow.hr.domain.entity.HrTrainingCertificateTemplate;
import com.cloudflow.hr.domain.entity.HrTrainingCourse;
import com.cloudflow.hr.domain.entity.HrTrainingInstructor;
import com.cloudflow.hr.domain.entity.HrTrainingPlan;
import com.cloudflow.hr.domain.entity.HrTrainingSession;
import com.cloudflow.hr.domain.vo.training.HrExamAttemptVO;
import com.cloudflow.hr.domain.vo.training.HrExamPaperVO;
import com.cloudflow.hr.domain.vo.training.HrExamQuestionBankVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingCategoryVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingCertificateTemplateVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingCertificateVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingCourseVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingEnrollmentVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingInstructorVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingPlanVO;
import com.cloudflow.hr.domain.vo.training.HrTrainingSessionVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrExamAttemptMapper;
import com.cloudflow.hr.mapper.HrExamPaperMapper;
import com.cloudflow.hr.mapper.HrExamQuestionBankMapper;
import com.cloudflow.hr.mapper.HrTrainingCategoryMapper;
import com.cloudflow.hr.mapper.HrTrainingCertificateMapper;
import com.cloudflow.hr.mapper.HrTrainingCertificateTemplateMapper;
import com.cloudflow.hr.mapper.HrTrainingCourseMapper;
import com.cloudflow.hr.mapper.HrTrainingEnrollmentMapper;
import com.cloudflow.hr.mapper.HrTrainingInstructorMapper;
import com.cloudflow.hr.mapper.HrTrainingPlanMapper;
import com.cloudflow.hr.mapper.HrTrainingSessionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 培训域资源查询与强类型维护服务（计划、分类、讲师、课程、班次、报名查询、题库、试卷、作答查询、证书及模板）。
 */
@Service
@RequiredArgsConstructor
public class HrTrainingResourceService {

    private final HrTrainingPlanMapper planMapper;
    private final HrTrainingCategoryMapper categoryMapper;
    private final HrTrainingInstructorMapper instructorMapper;
    private final HrTrainingCourseMapper courseMapper;
    private final HrTrainingSessionMapper sessionMapper;
    private final HrTrainingEnrollmentMapper enrollmentMapper;
    private final HrExamQuestionBankMapper questionBankMapper;
    private final HrExamPaperMapper paperMapper;
    private final HrExamAttemptMapper attemptMapper;
    private final HrTrainingCertificateMapper certificateMapper;
    private final HrTrainingCertificateTemplateMapper certificateTemplateMapper;
    private final HrDomainGuardService guardService;
    private final HrEssSupport essSupport;

    // ==================== 培训计划 ====================

    public PageResult<HrTrainingPlanVO> pagePlans(HrTrainingCommonQueryDTO query) {
        int pageNum = normalizePageNum(query);
        int pageSize = normalizePageSize(query);
        IPage<HrTrainingPlan> page = planMapper.selectPlanPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                trimOrNull(query == null ? null : query.getKeyword()),
                trimOrNull(query == null ? null : query.getStatus()));
        List<HrTrainingPlanVO> items = page.getRecords().stream().map(this::toPlanVO).toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    public HrTrainingPlanVO getPlan(Long id) {
        return toPlanVO(requirePlan(id));
    }

    @Audit(name = "新增HR培训计划", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public Long createPlan(HrTrainingPlanPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "培训计划不能为空");
        }
        HrTrainingPlan entity = new HrTrainingPlan();
        applyPlanPayload(entity, payload);
        entity.setTenantId(guardService.currentTenantId());
        if (!StringUtils.hasText(entity.getStatus())) {
            entity.setStatus("DRAFT");
        }
        entity.setDeleted(0);
        entity.setCreateBy(guardService.currentUserName());
        entity.setUpdateBy(guardService.currentUserName());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        planMapper.insert(entity);
        guardService.writeAuditLog("hr_training_plan", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Audit(name = "修改HR培训计划", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public void updatePlan(Long id, HrTrainingPlanPayload payload) {
        HrTrainingPlan before = requirePlan(id);
        HrTrainingPlan snapshot = copyEntity(before, new HrTrainingPlan());
        applyPlanPayload(before, payload);
        before.setUpdateBy(guardService.currentUserName());
        before.setUpdateTime(LocalDateTime.now());
        if (planMapper.updateById(before) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "培训计划已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_training_plan", id, "UPDATE", snapshot, before);
    }

    @Audit(name = "删除HR培训计划", providedSnapshots = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deletePlan(Long id) {
        HrTrainingPlan existing = findPlan(id);
        if (existing == null) {
            return;
        }
        HrTrainingPlan snapshot = copyEntity(existing, new HrTrainingPlan());
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (planMapper.updateById(existing) != 1) {
            throw HrHException.conflict("DELETE_CONFLICT", "培训计划已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_training_plan", id, "DELETE", snapshot, null);
    }

    @Audit(name = "HR培训计划状态变更", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public void changePlanStatus(Long id, String action) {
        HrTrainingPlan existing = requirePlan(id);
        HrTrainingPlan snapshot = copyEntity(existing, new HrTrainingPlan());
        existing.setStatus(statusFromAction(action));
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (planMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "培训计划状态变更冲突，请刷新后重试");
        }
        guardService.writeAuditLog("hr_training_plan", id, "STATUS", snapshot, existing);
    }

    // ==================== 培训分类 ====================

    public List<HrTrainingCategoryVO> listCategories(HrTrainingCommonQueryDTO query) {
        return categoryMapper.selectCategoryList(
                        guardService.currentTenantId(),
                        trimOrNull(query == null ? null : query.getKeyword()),
                        trimOrNull(query == null ? null : query.getStatus()))
                .stream()
                .map(this::toCategoryVO)
                .toList();
    }

    @Audit(name = "新增HR培训分类", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public Long createCategory(HrTrainingCategoryPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "培训分类不能为空");
        }
        HrTrainingCategory entity = new HrTrainingCategory();
        applyCategoryPayload(entity, payload);
        entity.setTenantId(guardService.currentTenantId());
        if (!StringUtils.hasText(entity.getStatus())) {
            entity.setStatus("ACTIVE");
        }
        entity.setDeleted(0);
        entity.setCreateBy(guardService.currentUserName());
        entity.setUpdateBy(guardService.currentUserName());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        categoryMapper.insert(entity);
        guardService.writeAuditLog("hr_training_category", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Audit(name = "修改HR培训分类", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public void updateCategory(Long id, HrTrainingCategoryPayload payload) {
        HrTrainingCategory existing = requireCategory(id);
        HrTrainingCategory snapshot = copyEntity(existing, new HrTrainingCategory());
        applyCategoryPayload(existing, payload);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (categoryMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "培训分类已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_training_category", id, "UPDATE", snapshot, existing);
    }

    @Audit(name = "删除HR培训分类", providedSnapshots = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        HrTrainingCategory existing = findCategory(id);
        if (existing == null) {
            return;
        }
        HrTrainingCategory snapshot = copyEntity(existing, new HrTrainingCategory());
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (categoryMapper.updateById(existing) != 1) {
            throw HrHException.conflict("DELETE_CONFLICT", "培训分类已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_training_category", id, "DELETE", snapshot, null);
    }

    // ==================== 培训讲师 ====================

    public PageResult<HrTrainingInstructorVO> pageInstructors(HrTrainingCommonQueryDTO query) {
        int pageNum = normalizePageNum(query);
        int pageSize = normalizePageSize(query);
        IPage<HrTrainingInstructor> page = instructorMapper.selectInstructorPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                trimOrNull(query == null ? null : query.getKeyword()),
                trimOrNull(query == null ? null : query.getStatus()),
                query == null ? null : query.getEmployeeId());
        List<HrTrainingInstructorVO> items = page.getRecords().stream().map(this::toInstructorVO).toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    @Audit(name = "新增HR培训讲师", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public Long createInstructor(HrTrainingInstructorPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "培训讲师不能为空");
        }
        HrTrainingInstructor entity = new HrTrainingInstructor();
        applyInstructorPayload(entity, payload);
        entity.setTenantId(guardService.currentTenantId());
        if (!StringUtils.hasText(entity.getStatus())) {
            entity.setStatus("ACTIVE");
        }
        entity.setDeleted(0);
        entity.setCreateBy(guardService.currentUserName());
        entity.setUpdateBy(guardService.currentUserName());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        instructorMapper.insert(entity);
        guardService.writeAuditLog("hr_training_instructor", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Audit(name = "修改HR培训讲师", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public void updateInstructor(Long id, HrTrainingInstructorPayload payload) {
        HrTrainingInstructor existing = requireInstructor(id);
        HrTrainingInstructor snapshot = copyEntity(existing, new HrTrainingInstructor());
        applyInstructorPayload(existing, payload);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (instructorMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "培训讲师已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_training_instructor", id, "UPDATE", snapshot, existing);
    }

    @Audit(name = "删除HR培训讲师", providedSnapshots = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteInstructor(Long id) {
        HrTrainingInstructor existing = findInstructor(id);
        if (existing == null) {
            return;
        }
        HrTrainingInstructor snapshot = copyEntity(existing, new HrTrainingInstructor());
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (instructorMapper.updateById(existing) != 1) {
            throw HrHException.conflict("DELETE_CONFLICT", "培训讲师已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_training_instructor", id, "DELETE", snapshot, null);
    }

    // ==================== 培训课程 ====================

    public PageResult<HrTrainingCourseVO> pageCourses(HrTrainingCommonQueryDTO query) {
        int pageNum = normalizePageNum(query);
        int pageSize = normalizePageSize(query);
        IPage<HrTrainingCourse> page = courseMapper.selectCoursePage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                trimOrNull(query == null ? null : query.getKeyword()),
                trimOrNull(query == null ? null : query.getStatus()));
        List<HrTrainingCourseVO> items = page.getRecords().stream().map(this::toCourseVO).toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    public HrTrainingCourseVO getCourse(Long id) {
        return toCourseVO(requireCourse(id));
    }

    @Audit(name = "新增HR培训课程", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public Long createCourse(HrTrainingCoursePayload payload) {
        assertCourseSkillTargetEntry(payload);
        HrTrainingCourse entity = new HrTrainingCourse();
        applyCoursePayload(entity, payload);
        entity.setTenantId(guardService.currentTenantId());
        if (!StringUtils.hasText(entity.getStatus())) {
            entity.setStatus("ACTIVE");
        }
        entity.setDeleted(0);
        entity.setCreateBy(guardService.currentUserName());
        entity.setUpdateBy(guardService.currentUserName());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        courseMapper.insert(entity);
        guardService.writeAuditLog("hr_training_course", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Audit(name = "修改HR培训课程", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public void updateCourse(Long id, HrTrainingCoursePayload payload) {
        assertCourseSkillTargetEntry(payload);
        HrTrainingCourse existing = requireCourse(id);
        HrTrainingCourse snapshot = copyEntity(existing, new HrTrainingCourse());
        applyCoursePayload(existing, payload);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (courseMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "培训课程已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_training_course", id, "UPDATE", snapshot, existing);
    }

    @Audit(name = "删除HR培训课程", providedSnapshots = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteCourse(Long id) {
        HrTrainingCourse existing = findCourse(id);
        if (existing == null) {
            return;
        }
        HrTrainingCourse snapshot = copyEntity(existing, new HrTrainingCourse());
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (courseMapper.updateById(existing) != 1) {
            throw HrHException.conflict("DELETE_CONFLICT", "培训课程已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_training_course", id, "DELETE", snapshot, null);
    }

    // ==================== 培训班次 ====================

    public PageResult<HrTrainingSessionVO> pageSessions(HrTrainingCommonQueryDTO query) {
        int pageNum = normalizePageNum(query);
        int pageSize = normalizePageSize(query);
        IPage<HrTrainingSession> page = sessionMapper.selectSessionPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                query == null ? null : query.getPlanId(),
                query == null ? null : query.getCourseId(),
                trimOrNull(query == null ? null : query.getStatus()),
                trimOrNull(query == null ? null : query.getKeyword()));
        List<HrTrainingSessionVO> items = page.getRecords().stream().map(this::toSessionVO).toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    public HrTrainingSessionVO getSession(Long id) {
        return toSessionVO(requireSession(id));
    }

    @Audit(name = "修改HR培训班次", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public void updateSession(Long id, HrTrainingSessionPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "班次数据不能为空");
        }
        HrTrainingSession existing = requireSession(id);
        HrTrainingSession snapshot = copyEntity(existing, new HrTrainingSession());
        applySessionPayload(existing, payload);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (sessionMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "培训班次已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_training_session", id, "UPDATE", snapshot, existing);
    }

    @Audit(name = "删除HR培训班次", providedSnapshots = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteSession(Long id) {
        HrTrainingSession existing = findSession(id);
        if (existing == null) {
            return;
        }
        HrTrainingSession snapshot = copyEntity(existing, new HrTrainingSession());
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (sessionMapper.updateById(existing) != 1) {
            throw HrHException.conflict("DELETE_CONFLICT", "培训班次已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_training_session", id, "DELETE", snapshot, null);
    }

    // ==================== 培训报名查询 ====================

    public PageResult<HrTrainingEnrollmentVO> pageEnrollments(HrTrainingCommonQueryDTO query, boolean mineOnly) {
        int pageNum = normalizePageNum(query);
        int pageSize = normalizePageSize(query);
        Long employeeId = mineOnly
                ? essSupport.currentEmployeeId()
                : (query == null ? null : query.getEmployeeId());
        IPage<HrTrainingEnrollmentVO> page = enrollmentMapper.selectEnrollmentPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                query == null ? null : query.getSessionId(),
                query == null ? null : query.getCourseId(),
                employeeId,
                trimOrNull(query == null ? null : query.getStatus()),
                trimOrNull(query == null ? null : query.getKeyword()));
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    // ==================== 考试题库 ====================

    public PageResult<HrExamQuestionBankVO> pageQuestions(HrTrainingCommonQueryDTO query) {
        int pageNum = normalizePageNum(query);
        int pageSize = normalizePageSize(query);
        Integer difficulty = parseInteger(query == null ? null : query.getDifficulty());
        IPage<HrExamQuestionBank> page = questionBankMapper.selectQuestionPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                trimOrNull(query == null ? null : query.getQuestionType()),
                difficulty,
                trimOrNull(query == null ? null : query.getStatus()),
                trimOrNull(query == null ? null : query.getKeyword()));
        List<HrExamQuestionBankVO> items = page.getRecords().stream().map(this::toQuestionVO).toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    public HrExamQuestionBankVO getQuestion(Long id) {
        return toQuestionVO(requireQuestion(id));
    }

    @Audit(name = "新增HR考试题目", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public Long createQuestion(HrExamQuestionBankPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "考试题目不能为空");
        }
        HrExamQuestionBank entity = new HrExamQuestionBank();
        applyQuestionPayload(entity, payload);
        entity.setTenantId(guardService.currentTenantId());
        if (!StringUtils.hasText(entity.getStatus())) {
            entity.setStatus("ACTIVE");
        }
        entity.setDeleted(0);
        entity.setCreateBy(guardService.currentUserName());
        entity.setUpdateBy(guardService.currentUserName());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        questionBankMapper.insert(entity);
        guardService.writeAuditLog("hr_exam_question_bank", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Audit(name = "修改HR考试题目", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public void updateQuestion(Long id, HrExamQuestionBankPayload payload) {
        HrExamQuestionBank existing = requireQuestion(id);
        HrExamQuestionBank snapshot = copyEntity(existing, new HrExamQuestionBank());
        applyQuestionPayload(existing, payload);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (questionBankMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "考试题目已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_exam_question_bank", id, "UPDATE", snapshot, existing);
    }

    @Audit(name = "删除HR考试题目", providedSnapshots = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteQuestion(Long id) {
        HrExamQuestionBank existing = findQuestion(id);
        if (existing == null) {
            return;
        }
        HrExamQuestionBank snapshot = copyEntity(existing, new HrExamQuestionBank());
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (questionBankMapper.updateById(existing) != 1) {
            throw HrHException.conflict("DELETE_CONFLICT", "考试题目已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_exam_question_bank", id, "DELETE", snapshot, null);
    }

    // ==================== 试卷与作答 ====================

    public PageResult<HrExamPaperVO> pagePapers(HrTrainingCommonQueryDTO query) {
        int pageNum = normalizePageNum(query);
        int pageSize = normalizePageSize(query);
        IPage<HrExamPaper> page = paperMapper.selectPaperPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                query == null ? null : query.getCourseId(),
                trimOrNull(query == null ? null : query.getStatus()),
                trimOrNull(query == null ? null : query.getKeyword()));
        List<HrExamPaperVO> items = page.getRecords().stream().map(this::toPaperVO).toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    public HrExamPaperVO getPaper(Long id) {
        return toPaperVO(requirePaper(id));
    }

    @Audit(name = "删除HR考试试卷", providedSnapshots = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deletePaper(Long id) {
        HrExamPaper existing = findPaper(id);
        if (existing == null) {
            return;
        }
        HrExamPaper snapshot = copyEntity(existing, new HrExamPaper());
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (paperMapper.updateById(existing) != 1) {
            throw HrHException.conflict("DELETE_CONFLICT", "考试试卷已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_exam_paper", id, "DELETE", snapshot, null);
    }

    public PageResult<HrExamAttemptVO> pageAttempts(HrTrainingCommonQueryDTO query, boolean mineOnly) {
        int pageNum = normalizePageNum(query);
        int pageSize = normalizePageSize(query);
        Long employeeId = mineOnly
                ? essSupport.currentEmployeeId()
                : (query == null ? null : query.getEmployeeId());
        IPage<HrExamAttempt> page = attemptMapper.selectAttemptPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                query == null ? null : query.getPaperId(),
                query == null ? null : query.getSessionId(),
                employeeId,
                trimOrNull(query == null ? null : query.getStatus()));
        List<HrExamAttemptVO> items = page.getRecords().stream().map(this::toAttemptVO).toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    public HrExamAttemptVO getAttempt(Long id) {
        HrExamAttempt attempt = attemptMapper.selectById(id);
        if (attempt == null || !Objects.equals(attempt.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("ATTEMPT_NOT_FOUND", "考试作答记录不存在：" + id);
        }
        return toAttemptVO(attempt);
    }

    // ==================== 培训证书与模板 ====================

    public PageResult<HrTrainingCertificateVO> pageCertificates(HrTrainingCommonQueryDTO query, boolean mineOnly) {
        int pageNum = normalizePageNum(query);
        int pageSize = normalizePageSize(query);
        Long employeeId = mineOnly
                ? essSupport.currentEmployeeId()
                : (query == null ? null : query.getEmployeeId());
        IPage<HrTrainingCertificateVO> page = certificateMapper.selectCertificatePage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                employeeId,
                query == null ? null : query.getCourseId(),
                query == null ? null : query.getSessionId(),
                trimOrNull(query == null ? null : query.getStatus()),
                trimOrNull(query == null ? null : query.getKeyword()));
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    public HrTrainingCertificateVO getCertificate(Long id) {
        HrTrainingCertificateVO vo = certificateMapper.selectCertificateById(guardService.currentTenantId(), id);
        if (vo == null) {
            throw new HrBusinessException("CERTIFICATE_NOT_FOUND", "培训证书不存在：" + id);
        }
        return vo;
    }

    public List<HrTrainingCertificateTemplateVO> listCertificateTemplates(HrTrainingCommonQueryDTO query) {
        return certificateTemplateMapper.selectTemplateList(
                        guardService.currentTenantId(),
                        trimOrNull(query == null ? null : query.getKeyword()),
                        trimOrNull(query == null ? null : query.getStatus()))
                .stream()
                .map(this::toCertificateTemplateVO)
                .toList();
    }

    @Audit(name = "新增培训证书模板", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public Long createCertificateTemplate(HrTrainingCertificateTemplatePayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "培训证书模板不能为空");
        }
        HrTrainingCertificateTemplate entity = new HrTrainingCertificateTemplate();
        applyTemplatePayload(entity, payload);
        entity.setTenantId(guardService.currentTenantId());
        if (!StringUtils.hasText(entity.getStatus())) {
            entity.setStatus("ACTIVE");
        }
        entity.setDeleted(0);
        entity.setCreateBy(guardService.currentUserName());
        entity.setUpdateBy(guardService.currentUserName());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        certificateTemplateMapper.insert(entity);
        guardService.writeAuditLog("hr_training_certificate_template", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Audit(name = "修改培训证书模板", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public void updateCertificateTemplate(Long id, HrTrainingCertificateTemplatePayload payload) {
        HrTrainingCertificateTemplate existing = requireCertificateTemplate(id);
        HrTrainingCertificateTemplate snapshot = copyEntity(existing, new HrTrainingCertificateTemplate());
        applyTemplatePayload(existing, payload);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (certificateTemplateMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "培训证书模板已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_training_certificate_template", id, "UPDATE", snapshot, existing);
    }

    @Audit(name = "删除培训证书模板", providedSnapshots = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteCertificateTemplate(Long id) {
        HrTrainingCertificateTemplate existing = findCertificateTemplate(id);
        if (existing == null) {
            return;
        }
        HrTrainingCertificateTemplate snapshot = copyEntity(existing, new HrTrainingCertificateTemplate());
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (certificateTemplateMapper.updateById(existing) != 1) {
            throw HrHException.conflict("DELETE_CONFLICT", "培训证书模板已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_training_certificate_template", id, "DELETE", snapshot, null);
    }

    // ==================== 内部校验与映射辅助 ====================

    private void assertCourseSkillTargetEntry(HrTrainingCoursePayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "培训课程不能为空");
        }
        if (payload.isSkillTargetSupplied()) {
            throw new HrHException("SKILL_TARGET_ENTRY_REQUIRED", "课程技能目标须由授权HR在技能管理中配置", 403);
        }
    }

    private HrTrainingPlan findPlan(Long id) {
        if (id == null) {
            return null;
        }
        HrTrainingPlan entity = planMapper.selectById(id);
        if (entity == null || Integer.valueOf(1).equals(entity.getDeleted())
                || !Objects.equals(entity.getTenantId(), guardService.currentTenantId())) {
            return null;
        }
        return entity;
    }

    private HrTrainingPlan requirePlan(Long id) {
        HrTrainingPlan entity = findPlan(id);
        if (entity == null) {
            throw new HrBusinessException("NOT_FOUND", "培训计划不存在：" + id);
        }
        return entity;
    }

    private HrTrainingCategory findCategory(Long id) {
        if (id == null) {
            return null;
        }
        HrTrainingCategory entity = categoryMapper.selectById(id);
        if (entity == null || Integer.valueOf(1).equals(entity.getDeleted())
                || !Objects.equals(entity.getTenantId(), guardService.currentTenantId())) {
            return null;
        }
        return entity;
    }

    private HrTrainingCategory requireCategory(Long id) {
        HrTrainingCategory entity = findCategory(id);
        if (entity == null) {
            throw new HrBusinessException("NOT_FOUND", "培训分类不存在：" + id);
        }
        return entity;
    }

    private HrTrainingInstructor findInstructor(Long id) {
        if (id == null) {
            return null;
        }
        HrTrainingInstructor entity = instructorMapper.selectById(id);
        if (entity == null || Integer.valueOf(1).equals(entity.getDeleted())
                || !Objects.equals(entity.getTenantId(), guardService.currentTenantId())) {
            return null;
        }
        return entity;
    }

    private HrTrainingInstructor requireInstructor(Long id) {
        HrTrainingInstructor entity = findInstructor(id);
        if (entity == null) {
            throw new HrBusinessException("NOT_FOUND", "培训讲师不存在：" + id);
        }
        return entity;
    }

    private HrTrainingCourse findCourse(Long id) {
        if (id == null) {
            return null;
        }
        HrTrainingCourse entity = courseMapper.selectById(id);
        if (entity == null || Integer.valueOf(1).equals(entity.getDeleted())
                || !Objects.equals(entity.getTenantId(), guardService.currentTenantId())) {
            return null;
        }
        return entity;
    }

    private HrTrainingCourse requireCourse(Long id) {
        HrTrainingCourse entity = findCourse(id);
        if (entity == null) {
            throw new HrBusinessException("NOT_FOUND", "培训课程不存在：" + id);
        }
        return entity;
    }

    private HrTrainingSession findSession(Long id) {
        if (id == null) {
            return null;
        }
        HrTrainingSession entity = sessionMapper.selectById(id);
        if (entity == null || Integer.valueOf(1).equals(entity.getDeleted())
                || !Objects.equals(entity.getTenantId(), guardService.currentTenantId())) {
            return null;
        }
        return entity;
    }

    private HrTrainingSession requireSession(Long id) {
        HrTrainingSession entity = findSession(id);
        if (entity == null) {
            throw new HrBusinessException("SESSION_NOT_FOUND", "培训班次不存在：" + id);
        }
        return entity;
    }

    private HrExamQuestionBank findQuestion(Long id) {
        if (id == null) {
            return null;
        }
        HrExamQuestionBank entity = questionBankMapper.selectById(id);
        if (entity == null || Integer.valueOf(1).equals(entity.getDeleted())
                || !Objects.equals(entity.getTenantId(), guardService.currentTenantId())) {
            return null;
        }
        return entity;
    }

    private HrExamQuestionBank requireQuestion(Long id) {
        HrExamQuestionBank entity = findQuestion(id);
        if (entity == null) {
            throw new HrBusinessException("NOT_FOUND", "考试题目不存在：" + id);
        }
        return entity;
    }

    private HrExamPaper findPaper(Long id) {
        if (id == null) {
            return null;
        }
        HrExamPaper entity = paperMapper.selectById(id);
        if (entity == null || Integer.valueOf(1).equals(entity.getDeleted())
                || !Objects.equals(entity.getTenantId(), guardService.currentTenantId())) {
            return null;
        }
        return entity;
    }

    private HrExamPaper requirePaper(Long id) {
        HrExamPaper entity = findPaper(id);
        if (entity == null) {
            throw new HrBusinessException("PAPER_NOT_FOUND", "考试试卷不存在：" + id);
        }
        return entity;
    }

    private HrTrainingCertificateTemplate findCertificateTemplate(Long id) {
        if (id == null) {
            return null;
        }
        HrTrainingCertificateTemplate entity = certificateTemplateMapper.selectById(id);
        if (entity == null || Integer.valueOf(1).equals(entity.getDeleted())
                || !Objects.equals(entity.getTenantId(), guardService.currentTenantId())) {
            return null;
        }
        return entity;
    }

    private HrTrainingCertificateTemplate requireCertificateTemplate(Long id) {
        HrTrainingCertificateTemplate entity = findCertificateTemplate(id);
        if (entity == null) {
            throw new HrBusinessException("NOT_FOUND", "培训证书模板不存在：" + id);
        }
        return entity;
    }

    private void applyPlanPayload(HrTrainingPlan entity, HrTrainingPlanPayload payload) {
        if (payload.getPlanNo() != null) entity.setPlanNo(payload.getPlanNo());
        if (payload.getPlanName() != null) entity.setPlanName(payload.getPlanName());
        if (payload.getPlanType() != null) entity.setPlanType(payload.getPlanType());
        if (payload.getYear() != null) entity.setYear(payload.getYear());
        if (payload.getQuarter() != null) entity.setQuarter(payload.getQuarter());
        if (payload.getDeptId() != null) entity.setDeptId(payload.getDeptId());
        if (payload.getOwnerId() != null) entity.setOwnerId(payload.getOwnerId());
        if (payload.getBudget() != null) entity.setBudget(payload.getBudget());
        if (payload.getStatus() != null) entity.setStatus(payload.getStatus());
        if (payload.getDescription() != null) entity.setDescription(payload.getDescription());
    }

    private void applyCategoryPayload(HrTrainingCategory entity, HrTrainingCategoryPayload payload) {
        if (payload.getParentId() != null) entity.setParentId(payload.getParentId());
        if (payload.getName() != null) entity.setName(payload.getName());
        if (payload.getSort() != null) entity.setSort(payload.getSort());
        if (payload.getStatus() != null) entity.setStatus(payload.getStatus());
    }

    private void applyInstructorPayload(HrTrainingInstructor entity, HrTrainingInstructorPayload payload) {
        if (payload.getInstructorName() != null) entity.setInstructorName(payload.getInstructorName());
        if (payload.getInstructorType() != null) entity.setInstructorType(payload.getInstructorType());
        if (payload.getEmployeeId() != null) entity.setEmployeeId(payload.getEmployeeId());
        if (payload.getExpertise() != null) entity.setExpertise(payload.getExpertise());
        if (payload.getBio() != null) entity.setBio(payload.getBio());
        if (payload.getContact() != null) entity.setContact(payload.getContact());
        if (payload.getHourlyRate() != null) entity.setHourlyRate(payload.getHourlyRate());
        if (payload.getStatus() != null) entity.setStatus(payload.getStatus());
    }

    private void applyCoursePayload(HrTrainingCourse entity, HrTrainingCoursePayload payload) {
        if (payload.getCourseCode() != null) entity.setCourseCode(payload.getCourseCode());
        if (payload.getCourseName() != null) entity.setCourseName(payload.getCourseName());
        if (payload.getCategoryId() != null) entity.setCategoryId(payload.getCategoryId());
        if (payload.getInstructorId() != null) entity.setInstructorId(payload.getInstructorId());
        if (payload.getMode() != null) entity.setMode(payload.getMode());
        if (payload.getDurationHours() != null) entity.setDurationHours(payload.getDurationHours());
        if (payload.getCreditHours() != null) entity.setCreditHours(payload.getCreditHours());
        if (payload.getCoverUrl() != null) entity.setCoverUrl(payload.getCoverUrl());
        if (payload.getMaterials() != null) entity.setMaterials(payload.getMaterials());
        if (payload.getDescription() != null) entity.setDescription(payload.getDescription());
        if (payload.getStatus() != null) entity.setStatus(payload.getStatus());
    }

    private void applySessionPayload(HrTrainingSession entity, HrTrainingSessionPayload payload) {
        if (payload.getPlanId() != null) entity.setPlanId(payload.getPlanId());
        if (payload.getCourseId() != null) entity.setCourseId(payload.getCourseId());
        if (payload.getSessionNo() != null) entity.setSessionNo(payload.getSessionNo());
        if (payload.getLocation() != null) entity.setLocation(payload.getLocation());
        if (payload.getStartTime() != null) entity.setStartTime(payload.getStartTime());
        if (payload.getEndTime() != null) entity.setEndTime(payload.getEndTime());
        if (payload.getCapacity() != null) entity.setCapacity(payload.getCapacity());
        if (payload.getEnrolledCount() != null) entity.setEnrolledCount(payload.getEnrolledCount());
        if (payload.getInstructorId() != null) entity.setInstructorId(payload.getInstructorId());
        if (payload.getStatus() != null) entity.setStatus(payload.getStatus());
        if (payload.getRemark() != null) entity.setRemark(payload.getRemark());
    }

    private void applyQuestionPayload(HrExamQuestionBank entity, HrExamQuestionBankPayload payload) {
        if (payload.getCategoryId() != null) entity.setCategoryId(payload.getCategoryId());
        if (payload.getQuestionType() != null) entity.setQuestionType(payload.getQuestionType());
        if (payload.getContent() != null) entity.setContent(payload.getContent());
        if (payload.getOptions() != null) entity.setOptions(payload.getOptions());
        if (payload.getAnswer() != null) entity.setAnswer(payload.getAnswer());
        if (payload.getScore() != null) entity.setScore(payload.getScore());
        if (payload.getDifficulty() != null) entity.setDifficulty(payload.getDifficulty());
        if (payload.getAnalysis() != null) entity.setAnalysis(payload.getAnalysis());
        if (payload.getStatus() != null) entity.setStatus(payload.getStatus());
    }

    private void applyTemplatePayload(HrTrainingCertificateTemplate entity, HrTrainingCertificateTemplatePayload payload) {
        if (payload.getTemplateCode() != null) entity.setTemplateCode(payload.getTemplateCode());
        if (payload.getTemplateName() != null) entity.setTemplateName(payload.getTemplateName());
        if (payload.getBackgroundUrl() != null) entity.setBackgroundUrl(payload.getBackgroundUrl());
        if (payload.getFields() != null) entity.setFields(payload.getFields());
        if (payload.getStatus() != null) entity.setStatus(payload.getStatus());
    }

    private HrTrainingPlanVO toPlanVO(HrTrainingPlan entity) {
        HrTrainingPlanVO vo = new HrTrainingPlanVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private HrTrainingCategoryVO toCategoryVO(HrTrainingCategory entity) {
        HrTrainingCategoryVO vo = new HrTrainingCategoryVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private HrTrainingInstructorVO toInstructorVO(HrTrainingInstructor entity) {
        HrTrainingInstructorVO vo = new HrTrainingInstructorVO();
        BeanUtils.copyProperties(entity, vo);
        if (!guardService.isPrivilegedUser() && StringUtils.hasText(vo.getContact())) {
            vo.setContact(SensitiveUtils.maskByFieldName("phone", vo.getContact()));
        }
        return vo;
    }

    private HrTrainingCourseVO toCourseVO(HrTrainingCourse entity) {
        HrTrainingCourseVO vo = new HrTrainingCourseVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private HrTrainingSessionVO toSessionVO(HrTrainingSession entity) {
        HrTrainingSessionVO vo = new HrTrainingSessionVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private HrExamQuestionBankVO toQuestionVO(HrExamQuestionBank entity) {
        HrExamQuestionBankVO vo = new HrExamQuestionBankVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private HrExamPaperVO toPaperVO(HrExamPaper entity) {
        HrExamPaperVO vo = new HrExamPaperVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private HrExamAttemptVO toAttemptVO(HrExamAttempt entity) {
        HrExamAttemptVO vo = new HrExamAttemptVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private HrTrainingCertificateTemplateVO toCertificateTemplateVO(HrTrainingCertificateTemplate entity) {
        HrTrainingCertificateTemplateVO vo = new HrTrainingCertificateTemplateVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private <T> T copyEntity(T source, T target) {
        BeanUtils.copyProperties(source, target);
        return target;
    }

    private String statusFromAction(String action) {
        return switch (String.valueOf(action).toLowerCase(Locale.ROOT)) {
            case "submit" -> "APPROVING";
            case "approve" -> "APPROVED";
            case "reject" -> "REJECTED";
            case "cancel" -> "CANCELLED";
            case "complete", "confirm" -> "COMPLETED";
            case "effective" -> "EFFECTIVE";
            default -> String.valueOf(action).toUpperCase(Locale.ROOT);
        };
    }

    private int normalizePageNum(HrTrainingCommonQueryDTO query) {
        return (query == null || query.getPageNum() == null || query.getPageNum() < 1) ? 1 : query.getPageNum();
    }

    private int normalizePageSize(HrTrainingCommonQueryDTO query) {
        if (query == null || query.getPageSize() == null || query.getPageSize() < 1) {
            return 20;
        }
        return Math.min(query.getPageSize(), 200);
    }

    private String trimOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private Integer parseInteger(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
