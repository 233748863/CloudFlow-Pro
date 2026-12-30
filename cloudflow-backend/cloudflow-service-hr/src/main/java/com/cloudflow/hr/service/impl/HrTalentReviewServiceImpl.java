package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.redis.config.RuntimeSysConfigService;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.cloudflow.hr.client.WorkflowServiceClient;
import com.cloudflow.hr.client.dto.ProcessStartDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentCalibrationSessionDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentParticipantDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentReviewDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentReviewQueryDTO;
import com.cloudflow.hr.domain.entity.HrAppraisalCycle;
import com.cloudflow.hr.domain.entity.HrAppraisalResult;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrTalentCalibrationSession;
import com.cloudflow.hr.domain.entity.HrTalentReview;
import com.cloudflow.hr.domain.entity.HrTalentReviewParticipant;
import com.cloudflow.hr.domain.vo.talent.HrTalentCalibrationSessionVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentParticipantVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentReviewListVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentReviewVO;
import com.cloudflow.hr.event.HrTalentReviewSubmittedEvent;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrAppraisalCycleMapper;
import com.cloudflow.hr.mapper.HrAppraisalResultMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrTalentCalibrationSessionMapper;
import com.cloudflow.hr.mapper.HrTalentReviewMapper;
import com.cloudflow.hr.mapper.HrTalentReviewParticipantMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrHException;
import com.cloudflow.hr.service.HrHSupport;
import com.cloudflow.hr.service.HrOrgDirectoryService;
import com.cloudflow.hr.service.IHrTalentReviewService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrTalentReviewServiceImpl implements IHrTalentReviewService {

    private final HrTalentReviewMapper reviewMapper;
    private final HrTalentReviewParticipantMapper participantMapper;
    private final HrTalentCalibrationSessionMapper calibrationSessionMapper;
    private final HrAppraisalCycleMapper appraisalCycleMapper;
    private final HrAppraisalResultMapper appraisalResultMapper;
    private final HrEmployeeMapper employeeMapper;
    private final HrOrgDirectoryService orgDirectoryService;
    private final HrDomainGuardService guardService;
    private final HrHSupport hrSupport;
    private final ObjectMapper objectMapper;
    private final WorkflowServiceClient workflowServiceClient;
    private final OutboxPublisher outboxPublisher;
    private final RuntimeSysConfigService runtimeSysConfigService;

    @Override
    @Audit(name = "新增人才盘点活动", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public Long createReview(HrTalentReviewDTO dto) {
        HrTalentReview review = new HrTalentReview();
        applyReviewDto(review, dto);
        review.setTenantId(guardService.currentTenantId());
        review.setStatus(StringUtils.hasText(review.getStatus()) ? review.getStatus() : "DRAFT");
        review.setDeleted(0);
        review.setCreateBy(guardService.currentUserName());
        review.setUpdateBy(guardService.currentUserName());
        review.setCreateTime(LocalDateTime.now());
        review.setUpdateTime(LocalDateTime.now());
        if (!StringUtils.hasText(review.getReviewNo())) {
            review.setReviewNo("TR-" + System.currentTimeMillis());
        }
        reviewMapper.insert(review);
        guardService.writeAuditLog("hr_talent_review", review.getId(), "CREATE", null, review);
        return review.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新人才评审", providedSnapshots = true)
    public void updateReview(Long reviewId, HrTalentReviewDTO dto) {
        HrTalentReview existing = requireReview(reviewId);
        HrTalentReview snapshot = new HrTalentReview();
        BeanUtils.copyProperties(existing, snapshot);
        applyReviewDto(existing, dto);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (reviewMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "人才盘点活动已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_talent_review", reviewId, "UPDATE", snapshot, existing);
    }

    @Override
    public PageResult<HrTalentReviewListVO> page(HrTalentReviewQueryDTO query) {
        int pageNum = (query == null || query.getPageNum() == null || query.getPageNum() < 1) ? 1 : query.getPageNum();
        int pageSize = (query == null || query.getPageSize() == null || query.getPageSize() < 1)
                ? 20 : Math.min(query.getPageSize(), 200);
        IPage<HrTalentReview> page = reviewMapper.selectReviewPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                trimOrNull(query == null ? null : query.getKeyword()),
                trimOrNull(query == null ? null : query.getStatus()),
                query == null ? null : query.getReviewYear(),
                trimOrNull(query == null ? null : query.getCycleType()),
                trimOrNull(query == null ? null : query.getScopeType()),
                query == null ? null : query.getOwnerId());
        List<HrTalentReviewListVO> items = page.getRecords().stream().map(this::toListVO).toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public HrTalentReviewVO getReview(Long reviewId) {
        HrTalentReview review = findReview(reviewId);
        if (review == null) {
            return null;
        }
        HrTalentReviewVO vo = new HrTalentReviewVO();
        BeanUtils.copyProperties(review, vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int snapshotPerformance(Long reviewId, Long cycleId) {
        HrTalentReview review = requireReview(reviewId);
        if (!"DRAFT".equals(review.getStatus()) && !"IN_PROGRESS".equals(review.getStatus())) {
            throw new HrBusinessException("REVIEW_STATUS_INVALID",
                    "盘点状态 " + review.getStatus() + " 不允许重新拉取业绩快照");
        }
        long tenantId = guardService.currentTenantId();
        HrAppraisalCycle cycle = appraisalCycleMapper.selectById(cycleId);
        if (cycle == null || Integer.valueOf(1).equals(cycle.getDeleted())
                || !Objects.equals(cycle.getTenantId(), tenantId)
                || !Set.of("COMPLETED", "PUBLISHED").contains(cycle.getStatus())) {
            throw new HrBusinessException("APPRAISAL_CYCLE_NOT_COMPLETED",
                    "统一绩效周期未完成发布，无法拉取业绩快照：" + cycleId);
        }
        List<HrAppraisalResult> results = appraisalResultMapper.selectByCycle(tenantId, cycleId);
        int inserted = 0;
        String operator = guardService.currentUserName();
        LocalDateTime now = LocalDateTime.now();
        for (HrAppraisalResult row : results) {
            Long empId = row.getEmployeeId();
            if (empId == null) {
                continue;
            }
            BigDecimal score = row.getFinalScore() != null ? row.getFinalScore() : row.getCalculatedScore();
            String band = performanceBand(score);
            if (participantMapper.countByReviewAndEmployee(tenantId, reviewId, empId) > 0) {
                continue;
            }
            HrTalentReviewParticipant p = new HrTalentReviewParticipant();
            p.setTenantId(tenantId);
            p.setReviewId(reviewId);
            p.setEmployeeId(empId);
            p.setPerformanceScore(score);
            p.setPerformanceBand(band);
            p.setPotentialBand("MEDIUM");
            p.setGridCell(computeGridCell(band, "MEDIUM"));
            p.setDeleted(0);
            p.setCreateBy(operator);
            p.setUpdateBy(operator);
            p.setCreateTime(now);
            p.setUpdateTime(now);
            participantMapper.insert(p);
            inserted++;
        }
        reviewMapper.updatePerformanceSnapshot(tenantId, reviewId, cycleId, now);
        log.info("拉取统一绩效快照完成，reviewId={}, cycleId={}, inserted={}", reviewId, cycleId, inserted);
        return inserted;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void upsertParticipant(Long reviewId, Long employeeId, HrTalentParticipantDTO dto) {
        long tenantId = guardService.currentTenantId();
        HrTalentReviewParticipant existing = participantMapper.selectByReviewAndEmployee(tenantId, reviewId, employeeId);
        if (existing == null) {
            existing = new HrTalentReviewParticipant();
            existing.setTenantId(tenantId);
            existing.setReviewId(reviewId);
            existing.setEmployeeId(employeeId);
            existing.setDeleted(0);
            existing.setCreateBy(guardService.currentUserName());
            applyParticipantPayload(existing, dto);
            existing.setGridCell(computeGridCell(existing.getPerformanceBand(), existing.getPotentialBand()));
            existing.setUpdateBy(guardService.currentUserName());
            existing.setCreateTime(LocalDateTime.now());
            existing.setUpdateTime(LocalDateTime.now());
            participantMapper.insert(existing);
            return;
        }
        applyParticipantPayload(existing, dto);
        existing.setGridCell(computeGridCell(existing.getPerformanceBand(), existing.getPotentialBand()));
        existing.setDecidedBy(UserContext.getUserId());
        existing.setDecidedAt(LocalDateTime.now());
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        participantMapper.updateById(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveGridCell(Long reviewId, Long employeeId, Integer gridCell) {
        if (gridCell == null || gridCell < 1 || gridCell > 9) {
            throw new HrBusinessException("INVALID_GRID_CELL", "gridCell 必须在 1-9 之间");
        }
        HrTalentReviewParticipant existing = participantMapper.selectByReviewAndEmployee(
                guardService.currentTenantId(), reviewId, employeeId);
        if (existing == null) {
            throw new HrBusinessException("PARTICIPANT_NOT_FOUND",
                    "盘点参与人不存在：reviewId=" + reviewId + ", employeeId=" + employeeId);
        }
        existing.setGridCell(gridCell);
        existing.setPerformanceBand(performanceBandFromCell(gridCell));
        existing.setPotentialBand(potentialBandFromCell(gridCell));
        existing.setDecidedBy(UserContext.getUserId());
        existing.setDecidedAt(LocalDateTime.now());
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        participantMapper.updateById(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String publish(Long reviewId) {
        HrTalentReview review = requireReview(reviewId);
        if (!"IN_PROGRESS".equals(review.getStatus()) && !"CALIBRATING".equals(review.getStatus())) {
            throw new HrBusinessException("REVIEW_STATUS_INVALID",
                    "盘点状态 " + review.getStatus() + " 不允许发起发布审批");
        }
        reviewMapper.updateStatus(guardService.currentTenantId(), reviewId, "CALIBRATING", LocalDateTime.now());
        HrTalentReviewSubmittedEvent event = new HrTalentReviewSubmittedEvent();
        event.setReviewId(reviewId);
        event.setReviewNo(review.getReviewNo());
        event.setSubmittedAt(LocalDateTime.now());
        publishTalentReviewSubmittedEvent(review, event);
        log.info("人才盘点发布已提交，reviewId={}", reviewId);
        return null;
    }

    @Override
    public Map<Integer, List<HrTalentParticipantVO>> loadNineBox(Long reviewId) {
        long tenantId = guardService.currentTenantId();
        List<HrTalentReviewParticipant> participants = participantMapper.selectByReview(tenantId, reviewId);
        Map<Integer, List<HrTalentParticipantVO>> result = new TreeMap<>();
        for (int i = 1; i <= 9; i++) {
            result.put(i, new ArrayList<>());
        }
        List<Long> employeeIds = participants.stream()
                .map(HrTalentReviewParticipant::getEmployeeId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, HrEmployee> employeeMap = new LinkedHashMap<>();
        Map<Long, String> deptNameMap = new LinkedHashMap<>();
        if (!employeeIds.isEmpty()) {
            List<HrEmployee> employeeList = employeeMapper.selectByIdsOrDepts(tenantId, employeeIds, null);
            List<Long> deptIds = new ArrayList<>();
            for (HrEmployee emp : employeeList) {
                if (emp != null && emp.getId() != null) {
                    employeeMap.put(emp.getId(), emp);
                    if (emp.getDeptId() != null) {
                        deptIds.add(emp.getDeptId());
                    }
                }
            }
            if (!deptIds.isEmpty()) {
                deptNameMap.putAll(orgDirectoryService.findDeptNames(tenantId, deptIds));
            }
        }
        for (HrTalentReviewParticipant p : participants) {
            Integer cell = p.getGridCell();
            if (cell == null || cell < 1 || cell > 9) {
                continue;
            }
            HrTalentParticipantVO vo = new HrTalentParticipantVO();
            BeanUtils.copyProperties(p, vo);
            HrEmployee emp = employeeMap.get(p.getEmployeeId());
            if (emp != null) {
                vo.setEmployeeName(emp.getName());
                vo.setEmployeeNo(emp.getEmployeeNo());
                if (emp.getDeptId() != null) {
                    vo.setDeptName(deptNameMap.get(emp.getDeptId()));
                }
            }
            result.get(cell).add(vo);
        }
        return result;
    }

    @Override
    @Audit(name = "创建校准会议", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public Long createCalibrationSession(Long reviewId, HrTalentCalibrationSessionDTO dto) {
        HrTalentCalibrationSession session = new HrTalentCalibrationSession();
        applyCalibrationSessionDto(session, dto);
        session.setTenantId(guardService.currentTenantId());
        session.setReviewId(reviewId);
        session.setStatus(StringUtils.hasText(session.getStatus()) ? session.getStatus() : "PLANNED");
        session.setDeleted(0);
        session.setCreateBy(guardService.currentUserName());
        session.setUpdateBy(guardService.currentUserName());
        session.setCreateTime(LocalDateTime.now());
        session.setUpdateTime(LocalDateTime.now());
        if (!StringUtils.hasText(session.getSessionNo())) {
            session.setSessionNo("CAL-" + reviewId + "-" + System.currentTimeMillis());
        }
        calibrationSessionMapper.insert(session);
        guardService.writeAuditLog("hr_talent_calibration_session", session.getId(), "CREATE", null, session);
        return session.getId();
    }

    @Override
    public PageResult<HrTalentCalibrationSessionVO> listCalibrationSessions(Long reviewId) {
        IPage<HrTalentCalibrationSession> page = calibrationSessionMapper.selectByReviewPage(
                new Page<>(1, 200), guardService.currentTenantId(), reviewId);
        List<HrTalentCalibrationSessionVO> items = page.getRecords().stream()
                .map(this::toCalibrationSessionVO)
                .toList();
        return PageResult.of(items, page.getTotal(), 1, 200);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新校准会议", providedSnapshots = true)
    public void updateCalibrationSession(Long sessionId, HrTalentCalibrationSessionDTO dto) {
        HrTalentCalibrationSession existing = calibrationSessionMapper.selectById(sessionId);
        if (existing == null || Integer.valueOf(1).equals(existing.getDeleted())
                || !Objects.equals(existing.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("SESSION_NOT_FOUND", "校准会议不存在：" + sessionId);
        }
        HrTalentCalibrationSession snapshot = new HrTalentCalibrationSession();
        BeanUtils.copyProperties(existing, snapshot);
        applyCalibrationSessionDto(existing, dto);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (calibrationSessionMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "校准会议已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_talent_calibration_session", sessionId, "UPDATE", snapshot, existing);
    }

    public void startTalentReviewWorkflow(HrTalentReview review) {
        Long startUserId = review.getOwnerId() != null
                ? hrSupport.linkedUser(hrSupport.employee(review.getOwnerId()))
                : UserContext.getUserId();
        if (startUserId == null || startUserId <= 0) {
            throw new HrBusinessException("EMPLOYEE_ACCOUNT_NOT_BOUND", "盘点责任人未绑定系统账号，无法发起审批");
        }
        ProcessStartDTO dto = new ProcessStartDTO();
        dto.setTenantId(review.getTenantId());
        dto.setProcessDefinitionKey(runtimeSysConfigService.getString(
                SysConfigKeys.HR_TALENT_REVIEW_PROCESS_KEY,
                "wf_hr_talent_review"));
        dto.setBusinessType("HR_TALENT_REVIEW");
        dto.setBusinessId(review.getId());
        dto.setBusinessNo(review.getReviewNo());
        dto.setProcessTitle("人才盘点发布-" + review.getReviewName());
        dto.setStartUserId(startUserId);
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("reviewId", review.getId());
        vars.put("reviewName", review.getReviewName());
        vars.put("scopeType", review.getScopeType());
        dto.setVariables(vars);
        R<String> response = workflowServiceClient.startProcess(dto);
        if (response == null || !response.isSuccess() || !StringUtils.hasText(response.getData())) {
            String msg = response == null ? "Workflow 服务无响应" : response.getMsg();
            throw new HrBusinessException("WORKFLOW_START_FAILED", "盘点发布流程启动失败：" + msg);
        }
        reviewMapper.bindProcessInstanceIdIfEmpty(review.getTenantId(), review.getId(),
                response.getData(), LocalDateTime.now());
        log.info("人才盘点发布已提交，reviewId={}, processInstanceId={}", review.getId(), response.getData());
    }

    private HrTalentReview findReview(Long id) {
        if (id == null) {
            return null;
        }
        HrTalentReview review = reviewMapper.selectById(id);
        if (review == null || Integer.valueOf(1).equals(review.getDeleted())
                || !Objects.equals(review.getTenantId(), guardService.currentTenantId())) {
            return null;
        }
        return review;
    }

    private HrTalentReview requireReview(Long id) {
        HrTalentReview review = findReview(id);
        if (review == null) {
            throw new HrBusinessException("REVIEW_NOT_FOUND", "盘点活动不存在：" + id);
        }
        return review;
    }

    private void applyReviewDto(HrTalentReview target, HrTalentReviewDTO dto) {
        if (dto.getReviewNo() != null) target.setReviewNo(dto.getReviewNo());
        if (dto.getReviewName() != null) target.setReviewName(dto.getReviewName());
        if (dto.getReviewYear() != null) target.setReviewYear(dto.getReviewYear());
        if (dto.getCycleType() != null) target.setCycleType(dto.getCycleType());
        if (dto.getScopeType() != null) target.setScopeType(dto.getScopeType());
        if (dto.getScopeValue() != null) target.setScopeValue(dto.getScopeValue());
        if (dto.getOwnerId() != null) target.setOwnerId(dto.getOwnerId());
        if (dto.getDeadline() != null) target.setDeadline(dto.getDeadline());
        if (dto.getPublishTime() != null) target.setPublishTime(dto.getPublishTime());
        if (dto.getStatus() != null) target.setStatus(dto.getStatus());
        if (dto.getDescription() != null) target.setDescription(dto.getDescription());
    }

    private void applyCalibrationSessionDto(HrTalentCalibrationSession target, HrTalentCalibrationSessionDTO dto) {
        if (dto.getSessionNo() != null) target.setSessionNo(dto.getSessionNo());
        if (dto.getSessionName() != null) target.setSessionName(dto.getSessionName());
        if (dto.getScheduledAt() != null) target.setScheduledAt(dto.getScheduledAt());
        if (dto.getLocation() != null) target.setLocation(dto.getLocation());
        if (dto.getFacilitatorId() != null) target.setFacilitatorId(dto.getFacilitatorId());
        if (dto.getParticipants() != null) target.setParticipants(dto.getParticipants());
        if (dto.getAgenda() != null) target.setAgenda(dto.getAgenda());
        if (dto.getMinutes() != null) target.setMinutes(dto.getMinutes());
        if (dto.getStatus() != null) target.setStatus(dto.getStatus());
    }

    private HrTalentReviewListVO toListVO(HrTalentReview entity) {
        HrTalentReviewListVO vo = new HrTalentReviewListVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private HrTalentCalibrationSessionVO toCalibrationSessionVO(HrTalentCalibrationSession entity) {
        HrTalentCalibrationSessionVO vo = new HrTalentCalibrationSessionVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private void applyParticipantPayload(HrTalentReviewParticipant target, HrTalentParticipantDTO dto) {
        if (dto.getPerformanceScore() != null) {
            target.setPerformanceScore(dto.getPerformanceScore());
            target.setPerformanceBand(performanceBand(target.getPerformanceScore()));
        }
        if (StringUtils.hasText(dto.getPerformanceBand())) {
            target.setPerformanceBand(dto.getPerformanceBand());
        }
        if (dto.getPotentialScore() != null) {
            target.setPotentialScore(dto.getPotentialScore());
            target.setPotentialBand(potentialBand(target.getPotentialScore()));
        }
        if (StringUtils.hasText(dto.getPotentialBand())) {
            target.setPotentialBand(dto.getPotentialBand());
        }
        if (dto.getCalibrationNotes() != null) {
            target.setCalibrationNotes(dto.getCalibrationNotes());
        }
        if (dto.getDevelopActionSummary() != null) {
            target.setDevelopActionSummary(dto.getDevelopActionSummary());
        }
    }

    private String performanceBand(BigDecimal score) {
        if (score == null) {
            return "MEDIUM";
        }
        if (score.compareTo(new BigDecimal("85")) >= 0) {
            return "HIGH";
        }
        if (score.compareTo(new BigDecimal("70")) >= 0) {
            return "MEDIUM";
        }
        return "LOW";
    }

    private String potentialBand(Integer score) {
        if (score == null) {
            return "MEDIUM";
        }
        if (score >= 4) {
            return "HIGH";
        }
        if (score == 3) {
            return "MEDIUM";
        }
        return "LOW";
    }

    private Integer computeGridCell(String performanceBand, String potentialBand) {
        int row = bandRow(performanceBand);
        int col = bandCol(potentialBand);
        return (row - 1) * 3 + col;
    }

    private int bandRow(String band) {
        if ("HIGH".equals(band)) {
            return 1;
        }
        if ("LOW".equals(band)) {
            return 3;
        }
        return 2;
    }

    private int bandCol(String band) {
        if ("HIGH".equals(band)) {
            return 1;
        }
        if ("LOW".equals(band)) {
            return 3;
        }
        return 2;
    }

    private String performanceBandFromCell(Integer cell) {
        if (cell == null) {
            return "MEDIUM";
        }
        int row = (cell - 1) / 3 + 1;
        return row == 1 ? "HIGH" : row == 2 ? "MEDIUM" : "LOW";
    }

    private String potentialBandFromCell(Integer cell) {
        if (cell == null) {
            return "MEDIUM";
        }
        int col = (cell - 1) % 3 + 1;
        return col == 1 ? "HIGH" : col == 2 ? "MEDIUM" : "LOW";
    }

    private String trimOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private void publishTalentReviewSubmittedEvent(HrTalentReview review, HrTalentReviewSubmittedEvent event) {
        try {
            BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                    .eventType("HR_TALENT_REVIEW_SUBMITTED")
                    .sourceModule("cloudflow-hr")
                    .sourceId(review.getId())
                    .tenantId(review.getTenantId())
                    .payload(objectMapper.writeValueAsString(event))
                    .build();
            outboxPublisher.publish(envelope);
        } catch (Exception e) {
            throw new HrBusinessException("WORKFLOW_EVENT_PUBLISH_FAILED", "人才盘点流程事件发布失败");
        }
    }
}
