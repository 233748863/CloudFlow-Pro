package com.cloudflow.hr.service;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.domain.entity.HrLmsCourse;
import com.cloudflow.hr.domain.entity.HrLmsEnrollment;
import com.cloudflow.hr.domain.entity.HrOkrKeyResult;
import com.cloudflow.hr.domain.entity.HrOkrObjective;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrOkrLmsMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * HR 三层 OKR 目标对齐追踪与 LMS 在线学习考试服务。
 */
@Service
@RequiredArgsConstructor
public class HrOkrLmsService {

    private static final Set<String> VALID_OKR_LEVELS = Set.of("COMPANY", "DEPT", "PERSONAL");
    private static final int MAX_ALLOWED_TAB_SWITCHES = 3;

    private final HrOkrLmsMapper mapper;
    private final ObjectMapper objectMapper;

    public record KrVO(
            Long krId, Long objectiveId, String title, String metricUnit,
            BigDecimal startValue, BigDecimal targetValue, BigDecimal currentValue,
            BigDecimal weightPct, BigDecimal progressPct, Long ownerId, String ownerName,
            String lastCheckinNote, LocalDateTime lastCheckinTime) implements Serializable { }

    public record ObjectiveNodeVO(
            Long objectiveId, String cycleName, String levelType, Long parentObjectiveId,
            Long ownerId, String ownerName, Long deptId, String title, String description,
            BigDecimal progressPct, Integer confidenceScore, String status,
            List<KrVO> keyResults, List<ObjectiveNodeVO> children) implements Serializable { }

    public record ObjectiveCreateRequest(
            String cycleName, String levelType, Long parentObjectiveId,
            Long ownerId, String ownerName, Long deptId,
            String title, String description, Integer confidenceScore) implements Serializable { }

    public record KrCreateRequest(
            String title, String metricUnit, BigDecimal startValue, BigDecimal targetValue,
            BigDecimal weightPct, Long ownerId, String ownerName) implements Serializable { }

    public record KrCheckinRequest(
            BigDecimal currentValue, Integer confidenceScore, String note) implements Serializable { }

    public record QuizQuestion(
            String questionId, String prompt, List<String> options, String correctOption, Integer points) implements Serializable { }

    public record CourseVO(
            Long courseId, String courseCode, String title, String category, String instructor,
            Integer durationMinutes, Integer passScore, boolean mandatory, String contentMarkdown,
            List<QuizQuestion> questions, String status, LocalDateTime updateTime) implements Serializable { }

    public record CourseCreateRequest(
            String courseCode, String title, String category, String instructor,
            Integer durationMinutes, Integer passScore, Boolean mandatory,
            String contentMarkdown, List<QuizQuestion> questions) implements Serializable { }

    public record EnrollmentVO(
            Long enrollmentId, Long courseId, Long employeeId, String employeeName,
            Integer progressPct, Integer examScore, boolean passed, Integer attemptCount,
            Integer tabSwitchCount, String status, LocalDateTime completedTime) implements Serializable { }

    public record ExamSubmitRequest(
            Map<String, String> answers, Integer tabSwitchCount) implements Serializable { }

    public record ExamGradeResultVO(
            Long enrollmentId, int score, int passScore, boolean passed,
            boolean cheatFlagged, int tabSwitchCount, String message) implements Serializable { }

    // ==================== 1. 三层 OKR 目标对齐 ====================

    public List<ObjectiveNodeVO> getOkrTree(String cycleName, String levelType) {
        Long tid = currentTenantId();
        List<HrOkrObjective> objectives = mapper.selectObjectives(tid, cycleName, levelType);
        if (objectives == null || objectives.isEmpty()) {
            return List.of();
        }
        List<Long> ids = objectives.stream().map(HrOkrObjective::getObjectiveId).toList();
        List<HrOkrKeyResult> krs = mapper.selectKeyResultsByObjectiveIds(tid, ids);
        Map<Long, List<KrVO>> krMap = new LinkedHashMap<>();
        if (krs != null) {
            for (HrOkrKeyResult kr : krs) {
                krMap.computeIfAbsent(kr.getObjectiveId(), k -> new ArrayList<>()).add(toKrVO(kr));
            }
        }
        Map<Long, List<HrOkrObjective>> childMap = new LinkedHashMap<>();
        List<HrOkrObjective> roots = new ArrayList<>();
        Set<Long> idSet = Set.copyOf(ids);
        for (HrOkrObjective obj : objectives) {
            if (obj.getParentObjectiveId() == null || !idSet.contains(obj.getParentObjectiveId())) {
                roots.add(obj);
            } else {
                childMap.computeIfAbsent(obj.getParentObjectiveId(), k -> new ArrayList<>()).add(obj);
            }
        }
        List<ObjectiveNodeVO> result = new ArrayList<>();
        for (HrOkrObjective root : roots) {
            result.add(buildTreeNode(root, krMap, childMap, 0));
        }
        return result;
    }

    @Audit(name = "创建OKR目标", highRisk = false)
    @Transactional(rollbackFor = Exception.class)
    public ObjectiveNodeVO createObjective(ObjectiveCreateRequest req) {
        if (req == null || !StringUtils.hasText(req.title()) || !StringUtils.hasText(req.cycleName())) {
            throw new HrBusinessException("OKR_INVALID", "周期与目标标题不能为空");
        }
        String level = req.levelType() == null ? "PERSONAL" : req.levelType().trim().toUpperCase(Locale.ROOT);
        if (!VALID_OKR_LEVELS.contains(level)) {
            throw new HrBusinessException("OKR_INVALID_LEVEL", "OKR 层级仅支持 COMPANY/DEPT/PERSONAL");
        }
        Long tid = currentTenantId();
        LocalDateTime now = LocalDateTime.now();
        int conf = req.confidenceScore() == null ? 7 : Math.max(1, Math.min(10, req.confidenceScore()));

        HrOkrObjective obj = new HrOkrObjective();
        obj.setTenantId(tid);
        obj.setCycleName(req.cycleName().trim());
        obj.setLevelType(level);
        obj.setParentObjectiveId(req.parentObjectiveId());
        obj.setOwnerId(req.ownerId() != null ? req.ownerId() : currentUserId());
        obj.setOwnerName(StringUtils.hasText(req.ownerName()) ? req.ownerName().trim() : currentUserName());
        obj.setDeptId(req.deptId());
        obj.setTitle(req.title().trim());
        obj.setDescription(req.description());
        obj.setProgressPct(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        obj.setConfidenceScore(conf);
        obj.setStatus(conf <= 4 ? "AT_RISK" : "ACTIVE");
        obj.setCreateBy(currentUserName());
        obj.setUpdateBy(currentUserName());
        obj.setCreateTime(now);
        obj.setUpdateTime(now);
        mapper.insertObjective(obj);
        return buildTreeNode(obj, Map.of(), Map.of(), 0);
    }

    @Transactional(rollbackFor = Exception.class)
    public KrVO addKeyResult(Long objectiveId, KrCreateRequest req) {
        if (objectiveId == null || req == null || !StringUtils.hasText(req.title())) {
            throw new HrBusinessException("OKR_KR_INVALID", "关键结果标题不能为空");
        }
        Long tid = currentTenantId();
        HrOkrObjective obj = mapper.selectObjectiveById(tid, objectiveId);
        if (obj == null) {
            throw new HrBusinessException("OKR_NOT_FOUND", "目标不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        BigDecimal start = req.startValue() == null ? BigDecimal.ZERO : req.startValue();
        BigDecimal target = req.targetValue() == null ? new BigDecimal("100.00") : req.targetValue();
        BigDecimal weight = req.weightPct() == null || req.weightPct().compareTo(BigDecimal.ZERO) <= 0
                ? new BigDecimal("100.00") : req.weightPct();

        HrOkrKeyResult kr = new HrOkrKeyResult();
        kr.setTenantId(tid);
        kr.setObjectiveId(objectiveId);
        kr.setTitle(req.title().trim());
        kr.setMetricUnit(StringUtils.hasText(req.metricUnit()) ? req.metricUnit().trim() : "%");
        kr.setStartValue(start);
        kr.setTargetValue(target);
        kr.setCurrentValue(start);
        kr.setWeightPct(weight);
        kr.setProgressPct(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        kr.setOwnerId(req.ownerId() != null ? req.ownerId() : obj.getOwnerId());
        kr.setOwnerName(StringUtils.hasText(req.ownerName()) ? req.ownerName().trim() : obj.getOwnerName());
        kr.setCreateBy(currentUserName());
        kr.setUpdateBy(currentUserName());
        kr.setCreateTime(now);
        kr.setUpdateTime(now);
        mapper.insertKeyResult(kr);
        return toKrVO(kr);
    }

    @Transactional(rollbackFor = Exception.class)
    public KrVO checkinKeyResult(Long krId, KrCheckinRequest req) {
        if (krId == null || req == null || req.currentValue() == null) {
            throw new HrBusinessException("OKR_CHECKIN_INVALID", "进展打卡当前值不能为空");
        }
        Long tid = currentTenantId();
        HrOkrKeyResult kr = mapper.selectKeyResultById(tid, krId);
        if (kr == null) {
            throw new HrBusinessException("OKR_KR_NOT_FOUND", "关键结果不存在");
        }
        BigDecimal progress = computeKrProgress(kr.getStartValue(), kr.getTargetValue(), req.currentValue());
        LocalDateTime now = LocalDateTime.now();
        mapper.updateKeyResultCheckin(tid, krId, req.currentValue(), progress, req.note(), now, currentUserName());

        // 自动按权重聚合重算所属 Objective 进度与风险状态
        HrOkrObjective obj = mapper.selectObjectiveById(tid, kr.getObjectiveId());
        if (obj != null) {
            List<HrOkrKeyResult> allKrs = mapper.selectKeyResultsByObjectiveIds(tid, List.of(obj.getObjectiveId()));
            BigDecimal weighted = computeWeightedObjectiveProgress(allKrs);
            int conf = req.confidenceScore() == null
                    ? (obj.getConfidenceScore() == null ? 7 : obj.getConfidenceScore())
                    : Math.max(1, Math.min(10, req.confidenceScore()));
            String nextStatus = weighted.compareTo(new BigDecimal("100.00")) >= 0
                    ? "COMPLETED" : (conf <= 4 ? "AT_RISK" : "ACTIVE");
            mapper.updateObjectiveProgress(tid, obj.getObjectiveId(), weighted, conf, nextStatus, currentUserName(), now);
        }
        kr.setCurrentValue(req.currentValue());
        kr.setProgressPct(progress);
        kr.setLastCheckinNote(req.note());
        kr.setLastCheckinTime(now);
        return toKrVO(kr);
    }

    public static BigDecimal computeKrProgress(BigDecimal start, BigDecimal target, BigDecimal current) {
        BigDecimal s = start == null ? BigDecimal.ZERO : start;
        BigDecimal t = target == null ? new BigDecimal("100") : target;
        BigDecimal c = current == null ? s : current;
        BigDecimal span = t.subtract(s);
        if (span.compareTo(BigDecimal.ZERO) == 0) {
            return c.compareTo(t) >= 0 ? new BigDecimal("100.00") : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal pct = c.subtract(s).multiply(new BigDecimal("100")).divide(span, 2, RoundingMode.HALF_UP);
        if (pct.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (pct.compareTo(new BigDecimal("100.00")) > 0) {
            return new BigDecimal("100.00");
        }
        return pct;
    }

    public static BigDecimal computeWeightedObjectiveProgress(List<HrOkrKeyResult> krs) {
        if (krs == null || krs.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal totalWeight = BigDecimal.ZERO;
        BigDecimal weightedSum = BigDecimal.ZERO;
        for (HrOkrKeyResult kr : krs) {
            BigDecimal w = kr.getWeightPct() == null || kr.getWeightPct().compareTo(BigDecimal.ZERO) <= 0
                    ? BigDecimal.ONE : kr.getWeightPct();
            BigDecimal p = kr.getProgressPct() == null ? BigDecimal.ZERO : kr.getProgressPct();
            totalWeight = totalWeight.add(w);
            weightedSum = weightedSum.add(w.multiply(p));
        }
        if (totalWeight.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return weightedSum.divide(totalWeight, 2, RoundingMode.HALF_UP);
    }

    // ==================== 2. LMS 课程学习与防切屏考试 ====================

    public List<CourseVO> listCourses(String category, String status) {
        Long tid = currentTenantId();
        List<HrLmsCourse> rows = mapper.selectCourses(tid, category, status);
        return rows == null ? List.of() : rows.stream().map(this::toCourseVO).toList();
    }

    @Audit(name = "发布LMS在线学习课程", highRisk = false)
    @Transactional(rollbackFor = Exception.class)
    public CourseVO createCourse(CourseCreateRequest req) {
        if (req == null || !StringUtils.hasText(req.title())) {
            throw new HrBusinessException("LMS_COURSE_INVALID", "课程标题不能为空");
        }
        Long tid = currentTenantId();
        LocalDateTime now = LocalDateTime.now();
        String code = StringUtils.hasText(req.courseCode())
                ? req.courseCode().trim().toUpperCase(Locale.ROOT)
                : "CRS-" + (System.currentTimeMillis() % 1_000_000L);
        HrLmsCourse course = new HrLmsCourse();
        course.setTenantId(tid);
        course.setCourseCode(code);
        course.setTitle(req.title().trim());
        course.setCategory(StringUtils.hasText(req.category()) ? req.category().trim().toUpperCase(Locale.ROOT) : "GENERAL");
        course.setInstructor(req.instructor());
        course.setDurationMinutes(req.durationMinutes() == null ? 30 : Math.max(5, req.durationMinutes()));
        course.setPassScore(req.passScore() == null ? 60 : Math.max(1, Math.min(100, req.passScore())));
        course.setMandatoryFlag(Boolean.TRUE.equals(req.mandatory()) ? 1 : 0);
        course.setContentMarkdown(req.contentMarkdown());
        course.setQuizJson(encodeQuiz(req.questions()));
        course.setStatus("PUBLISHED");
        course.setCreateBy(currentUserName());
        course.setUpdateBy(currentUserName());
        course.setCreateTime(now);
        course.setUpdateTime(now);
        mapper.insertCourse(course);
        return toCourseVO(course);
    }

    public List<EnrollmentVO> listMyEnrollments() {
        List<HrLmsEnrollment> rows = mapper.selectEnrollmentsByEmployee(currentTenantId(), currentUserId());
        return rows == null ? List.of() : rows.stream().map(HrOkrLmsService::toEnrollmentVO).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public EnrollmentVO enrollAndUpdateProgress(Long courseId, Integer progressPct) {
        Long tid = currentTenantId();
        HrLmsCourse course = mapper.selectCourseById(tid, courseId);
        if (course == null) {
            throw new HrBusinessException("LMS_COURSE_NOT_FOUND", "课程不存在");
        }
        Long empId = currentUserId();
        int pct = progressPct == null ? 0 : Math.max(0, Math.min(100, progressPct));
        LocalDateTime now = LocalDateTime.now();
        HrLmsEnrollment existing = mapper.selectEnrollment(tid, courseId, empId);
        if (existing == null) {
            HrLmsEnrollment en = new HrLmsEnrollment();
            en.setTenantId(tid);
            en.setCourseId(courseId);
            en.setEmployeeId(empId);
            en.setEmployeeName(currentUserName());
            en.setProgressPct(pct);
            en.setPassedFlag(0);
            en.setAttemptCount(0);
            en.setTabSwitchCount(0);
            en.setStatus(pct > 0 ? "LEARNING" : "ENROLLED");
            en.setCreateBy(currentUserName());
            en.setUpdateBy(currentUserName());
            en.setCreateTime(now);
            en.setUpdateTime(now);
            mapper.insertEnrollment(en);
            return toEnrollmentVO(en);
        }
        int mergedPct = Math.max(existing.getProgressPct() == null ? 0 : existing.getProgressPct(), pct);
        String nextStatus = Integer.valueOf(1).equals(existing.getPassedFlag()) ? "PASSED" : "LEARNING";
        mapper.updateEnrollmentProgress(tid, existing.getEnrollmentId(), mergedPct, nextStatus, currentUserName(), now);
        existing.setProgressPct(mergedPct);
        existing.setStatus(nextStatus);
        return toEnrollmentVO(existing);
    }

    @Transactional(rollbackFor = Exception.class)
    public ExamGradeResultVO submitExam(Long courseId, ExamSubmitRequest req) {
        Long tid = currentTenantId();
        HrLmsCourse course = mapper.selectCourseById(tid, courseId);
        if (course == null) {
            throw new HrBusinessException("LMS_COURSE_NOT_FOUND", "课程不存在");
        }
        EnrollmentVO en = enrollAndUpdateProgress(courseId, 100);
        List<QuizQuestion> questions = decodeQuiz(course.getQuizJson());
        int passScore = course.getPassScore() == null ? 60 : course.getPassScore();
        int switches = req == null || req.tabSwitchCount() == null ? 0 : Math.max(0, req.tabSwitchCount());
        ExamGradeResultVO grade = gradeQuiz(
                en.enrollmentId(), questions, req == null ? Map.of() : req.answers(), passScore, switches);

        HrLmsEnrollment current = mapper.selectEnrollment(tid, courseId, currentUserId());
        int totalAttempts = (current == null || current.getAttemptCount() == null ? 0 : current.getAttemptCount()) + 1;
        int totalSwitches = (current == null || current.getTabSwitchCount() == null ? 0 : current.getTabSwitchCount()) + switches;
        int bestScore = current != null && current.getExamScore() != null
                ? Math.max(current.getExamScore(), grade.score()) : grade.score();
        boolean finalPassed = grade.passed() || (current != null && Integer.valueOf(1).equals(current.getPassedFlag()));
        LocalDateTime now = LocalDateTime.now();
        mapper.updateEnrollmentExamResult(
                tid, en.enrollmentId(), bestScore, finalPassed ? 1 : 0, totalAttempts, totalSwitches,
                finalPassed ? "PASSED" : "FAILED", finalPassed ? now : null, currentUserName(), now);
        return grade;
    }

    public static ExamGradeResultVO gradeQuiz(
            Long enrollmentId,
            List<QuizQuestion> questions,
            Map<String, String> answers,
            int passScore,
            int tabSwitchCount) {
        boolean cheatFlagged = tabSwitchCount > MAX_ALLOWED_TAB_SWITCHES;
        if (cheatFlagged) {
            return new ExamGradeResultVO(
                    enrollmentId, 0, passScore, false, true, tabSwitchCount,
                    "检测到考试切屏 " + tabSwitchCount + " 次超过防作弊阈值(" + MAX_ALLOWED_TAB_SWITCHES + "次)，本次成绩作废");
        }
        if (questions == null || questions.isEmpty()) {
            return new ExamGradeResultVO(enrollmentId, 100, passScore, true, false, tabSwitchCount, "完成学习自动结业");
        }
        int totalPoints = 0;
        int earned = 0;
        Map<String, String> safeAns = answers == null ? Map.of() : answers;
        for (QuizQuestion q : questions) {
            int pts = q.points() == null || q.points() <= 0 ? 10 : q.points();
            totalPoints += pts;
            String given = safeAns.get(q.questionId());
            if (given != null && q.correctOption() != null && given.trim().equalsIgnoreCase(q.correctOption().trim())) {
                earned += pts;
            }
        }
        int normalizedScore = totalPoints <= 0 ? 0 : (int) Math.round((earned * 100.0) / totalPoints);
        boolean passed = normalizedScore >= passScore;
        return new ExamGradeResultVO(
                enrollmentId, normalizedScore, passScore, passed, false, tabSwitchCount,
                passed ? "恭喜通过随堂考核" : "未达及格线(" + passScore + "分)，请复习后重考");
    }

    private ObjectiveNodeVO buildTreeNode(
            HrOkrObjective obj,
            Map<Long, List<KrVO>> krMap,
            Map<Long, List<HrOkrObjective>> childMap,
            int depth) {
        List<ObjectiveNodeVO> children = new ArrayList<>();
        if (depth < 5) {
            for (HrOkrObjective child : childMap.getOrDefault(obj.getObjectiveId(), List.of())) {
                children.add(buildTreeNode(child, krMap, childMap, depth + 1));
            }
        }
        return new ObjectiveNodeVO(
                obj.getObjectiveId(), obj.getCycleName(), obj.getLevelType(), obj.getParentObjectiveId(),
                obj.getOwnerId(), obj.getOwnerName(), obj.getDeptId(), obj.getTitle(), obj.getDescription(),
                obj.getProgressPct(), obj.getConfidenceScore(), obj.getStatus(),
                krMap.getOrDefault(obj.getObjectiveId(), List.of()), children);
    }

    private CourseVO toCourseVO(HrLmsCourse c) {
        return new CourseVO(
                c.getCourseId(), c.getCourseCode(), c.getTitle(), c.getCategory(), c.getInstructor(),
                c.getDurationMinutes(), c.getPassScore(), Integer.valueOf(1).equals(c.getMandatoryFlag()),
                c.getContentMarkdown(), decodeQuiz(c.getQuizJson()), c.getStatus(), c.getUpdateTime());
    }

    private static KrVO toKrVO(HrOkrKeyResult kr) {
        return new KrVO(kr.getKrId(), kr.getObjectiveId(), kr.getTitle(), kr.getMetricUnit(),
                kr.getStartValue(), kr.getTargetValue(), kr.getCurrentValue(), kr.getWeightPct(),
                kr.getProgressPct(), kr.getOwnerId(), kr.getOwnerName(),
                kr.getLastCheckinNote(), kr.getLastCheckinTime());
    }

    private static EnrollmentVO toEnrollmentVO(HrLmsEnrollment e) {
        return new EnrollmentVO(e.getEnrollmentId(), e.getCourseId(), e.getEmployeeId(), e.getEmployeeName(),
                e.getProgressPct(), e.getExamScore(), Integer.valueOf(1).equals(e.getPassedFlag()),
                e.getAttemptCount(), e.getTabSwitchCount(), e.getStatus(), e.getCompletedTime());
    }

    private String encodeQuiz(List<QuizQuestion> questions) {
        if (questions == null || questions.isEmpty()) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(questions);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<QuizQuestion> decodeQuiz(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            List<QuizQuestion> parsed = objectMapper.readValue(json, new TypeReference<List<QuizQuestion>>() { });
            return parsed == null ? List.of() : parsed;
        } catch (Exception e) {
            return List.of();
        }
    }

    private Long currentTenantId() {
        Long tid = TenantContext.getTenantId();
        if (tid != null && tid > 0) return tid;
        tid = UserContext.getTenantId();
        return tid == null ? 100000L : tid;
    }

    private Long currentUserId() {
        Long uid = UserContext.getUserId();
        return uid == null ? 1L : uid;
    }

    private String currentUserName() {
        return StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system";
    }
}
