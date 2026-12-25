package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.web.MapConverters;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.domain.dto.HrPerformanceInterviewPayload;
import com.cloudflow.hr.domain.dto.HrPerformanceObjectiveTreePayload;
import com.cloudflow.hr.domain.dto.HrPerformanceResultUpdatePayload;
import com.cloudflow.hr.domain.dto.HrPerformanceSalaryAdjustmentRequest;
import com.cloudflow.hr.domain.dto.HrPerformanceSplitPayload;
import com.cloudflow.hr.domain.dto.performance.HrPerformanceCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrCompChange;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrEmployeeComp;
import com.cloudflow.hr.domain.entity.HrPerformanceAssignment;
import com.cloudflow.hr.domain.entity.HrPerformanceInterview;
import com.cloudflow.hr.domain.entity.HrPerformanceObjective;
import com.cloudflow.hr.domain.entity.HrPerformanceResult;
import com.cloudflow.hr.domain.entity.HrPerformanceSalaryAdjustment;
import com.cloudflow.hr.domain.vo.performance.HrPerformanceInterviewVO;
import com.cloudflow.hr.domain.vo.performance.HrPerformanceObjectiveTreeVO;
import com.cloudflow.hr.domain.vo.performance.HrPerformanceObjectiveVO;
import com.cloudflow.hr.domain.vo.performance.HrPerformanceOverviewVO;
import com.cloudflow.hr.domain.vo.performance.HrPerformanceSalaryAdjustmentVO;
import com.cloudflow.hr.mapper.HrAuditLogMapper;
import com.cloudflow.hr.mapper.HrCompChangeMapper;
import com.cloudflow.hr.mapper.HrEmployeeCompMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrPerformanceAssignmentMapper;
import com.cloudflow.hr.mapper.HrPerformanceInterviewMapper;
import com.cloudflow.hr.mapper.HrPerformanceObjectiveMapper;
import com.cloudflow.hr.mapper.HrPerformanceResultMapper;
import com.cloudflow.hr.mapper.HrPerformanceSalaryAdjustmentMapper;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrWorkflowBridgeService;
import com.cloudflow.hr.service.IHrPerformanceService;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.redis.lock.DistributedLock;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HrPerformanceServiceImpl implements IHrPerformanceService {

    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() {};
    private static final TypeReference<List<LinkedHashMap<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {};

    private final ObjectMapper objectMapper;
    private final HrPerformanceObjectiveMapper objectiveMapper;
    private final HrPerformanceAssignmentMapper assignmentMapper;
    private final HrPerformanceResultMapper performanceResultMapper;
    private final HrEmployeeCompMapper employeeCompMapper;
    private final HrCompChangeMapper compChangeMapper;
    private final HrEmployeeMapper employeeMapper;
    private final HrPerformanceSalaryAdjustmentMapper performanceSalaryAdjustmentMapper;
    private final HrPerformanceInterviewMapper interviewMapper;
    private final HrAuditLogMapper auditLogMapper;
    private final HrDomainGuardService guardService;
    private final HrWorkflowBridgeService workflowBridgeService;

    @Override
    public PageResult<HrPerformanceObjectiveVO> listObjectives(HrPerformanceCommonQueryDTO queryDTO) {
        Map<String, Object> query = MapConverters.toServiceQuery(queryDTO, objectMapper);
        String keyword = text(query.get("keyword"));
        String status = text(query.get("status"));
        int pageNum = Math.max(1, toInt(query.get("pageNum"), toInt(query.get("current"), 1)));
        int pageSize = Math.min(500, Math.max(1, toInt(query.get("pageSize"), toInt(query.get("size"), 50))));

        LambdaQueryWrapper<HrPerformanceObjective> wrapper = new LambdaQueryWrapper<HrPerformanceObjective>()
                .eq(HrPerformanceObjective::getTenantId, tenantId())
                .eq(HrPerformanceObjective::getDeleted, 0);
        if (StringUtils.hasText(keyword)) {
            String like = keyword.trim();
            wrapper.and(w -> w.like(HrPerformanceObjective::getObjectiveNo, like)
                    .or().like(HrPerformanceObjective::getObjectiveName, like)
                    .or().like(HrPerformanceObjective::getCycleName, like));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(HrPerformanceObjective::getStatus, status.trim());
        }
        List<Long> visibleDeptIds = currentVisibleDeptIds();
        if (visibleDeptIds != null) {
            List<Long> visibleEmployeeIds = visibleDeptIds.isEmpty()
                    ? List.of()
                    : employeeMapper.selectList(new LambdaQueryWrapper<HrEmployee>()
                            .select(HrEmployee::getId)
                            .eq(HrEmployee::getTenantId, tenantId())
                            .eq(HrEmployee::getDeleted, 0)
                            .in(HrEmployee::getDeptId, visibleDeptIds))
                    .stream().map(HrEmployee::getId).toList();
            wrapper.in(HrPerformanceObjective::getOwnerEmployeeId,
                    visibleEmployeeIds.isEmpty() ? List.of(-1L) : visibleEmployeeIds);
        }
        wrapper.orderByDesc(HrPerformanceObjective::getUpdateTime).orderByDesc(HrPerformanceObjective::getId);

        IPage<HrPerformanceObjective> page = objectiveMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<Map<String, Object>> records = page.getRecords().stream()
                .map(this::toMap)
                .map(this::normalizeObjectiveRow)
                .toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("records", records);
        result.put("rows", records);
        result.put("total", page.getTotal());
        result.put("current", pageNum);
        result.put("size", pageSize);
        return MapConverters.toPageResult(result, HrPerformanceObjectiveVO.class, objectMapper);
    }

    @Override
    public HrPerformanceObjectiveTreeVO getObjectiveTree(Long id) {
        Map<String, Object> objective = getObjective(id);
        if (objective.isEmpty()) {
            return new HrPerformanceObjectiveTreeVO();
        }
        List<Map<String, Object>> salaryAdjustments = performanceSalaryAdjustmentMapper.selectList(
                        new LambdaQueryWrapper<HrPerformanceSalaryAdjustment>()
                                .eq(HrPerformanceSalaryAdjustment::getObjectiveId, id)
                                .orderByDesc(HrPerformanceSalaryAdjustment::getId))
                .stream()
                .map(this::toMap)
                .toList();

        Map<String, Object> result = new LinkedHashMap<>(objective);
        result.put("salaryAdjustments", salaryAdjustments);
        return objectMapper.convertValue(result, HrPerformanceObjectiveTreeVO.class);
    }

    @Override
    public HrPerformanceOverviewVO getOverview() {
        List<HrPerformanceObjective> rows = objectiveMapper.selectList(
                new LambdaQueryWrapper<HrPerformanceObjective>()
                        .select(HrPerformanceObjective::getStatus)
                        .eq(HrPerformanceObjective::getTenantId, tenantId())
                        .eq(HrPerformanceObjective::getDeleted, 0));
        int draftCount = 0;
        int planApprovingCount = 0;
        int runningCount = 0;
        int resultApprovingCount = 0;
        int completedCount = 0;
        for (HrPerformanceObjective row : rows) {
            String status = text(row.getStatus()).toUpperCase(Locale.ROOT);
            switch (status) {
                case "DRAFT", "REJECTED" -> draftCount++;
                case "PLAN_APPROVING" -> planApprovingCount++;
                case "PLAN_APPROVED" -> runningCount++;
                case "RESULT_APPROVING" -> resultApprovingCount++;
                case "COMPLETED" -> completedCount++;
                default -> {
                }
            }
        }
        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("draftCount", draftCount);
        overview.put("planApprovingCount", planApprovingCount);
        overview.put("runningCount", runningCount);
        overview.put("resultApprovingCount", resultApprovingCount);
        overview.put("completedCount", completedCount);
        overview.put("objectiveCount", rows.size());
        overview.put("activeObjectiveCount", runningCount);
        overview.put("completedObjectiveCount", completedCount);
        return objectMapper.convertValue(overview, HrPerformanceOverviewVO.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createObjective(HrPerformanceObjectiveTreePayload payload) {
        Map<String, Object> payloadMap = objectMapper.convertValue(payload, MAP_TYPE);
        List<Map<String, Object>> categoryDefinitions = asMapList(payloadMap.get("categoryDefinitions"));
        List<Map<String, Object>> metrics = asMapList(payloadMap.get("metrics"));
        List<Map<String, Object>> departmentAssignments = asMapList(payloadMap.get("departmentAssignments"));

        Map<String, Object> metricConfig = new LinkedHashMap<>();
        metricConfig.put("totalTargetAmount", toDecimal(payloadMap.get("totalTargetAmount")));
        metricConfig.put("scoreCap", toDecimal(payloadMap.get("scoreCap"), BigDecimal.valueOf(120)));
        metricConfig.put("categoryCodes", normalizeStringList(payloadMap.get("categoryCodes")));
        metricConfig.put("categoryDefinitions", categoryDefinitions);
        metricConfig.put("metrics", metrics);
        metricConfig.put("assignmentMeta", new LinkedHashMap<>());

        String objectiveNo = text(payloadMap.get("objectiveNo"));
        if (!StringUtils.hasText(objectiveNo)) {
            objectiveNo = "HRPF" + System.currentTimeMillis();
        }

        HrPerformanceObjective objective = new HrPerformanceObjective();
        objective.setTenantId(tenantId());
        objective.setObjectiveNo(objectiveNo);
        objective.setCycleName(requireText(payloadMap.get("cycleName"), "cycleName"));
        objective.setCycleStartDate(LocalDate.parse(requireText(payloadMap.get("cycleStartDate"), "cycleStartDate")));
        objective.setCycleEndDate(LocalDate.parse(requireText(payloadMap.get("cycleEndDate"), "cycleEndDate")));
        objective.setObjectiveName(requireText(payloadMap.get("objectiveName"), "objectiveName"));
        objective.setOwnerEmployeeId(resolveOwnerEmployeeId(departmentAssignments));
        objective.setMetricConfig(objectMapper.valueToTree(metricConfig));
        objective.setStatus("DRAFT");
        String operatorName = guardService.currentUserName();
        objective.setCreateBy(operatorName);
        objective.setUpdateBy(operatorName);
        objective.setDeleted(0);
        objectiveMapper.insert(objective);
        Long objectiveId = objective.getId();

        Map<String, Object> assignmentMeta = new LinkedHashMap<>();
        for (Map<String, Object> dept : departmentAssignments) {
            Long deptId = toLong(dept.get("deptId"));
            if (deptId == null) {
                continue;
            }
            BigDecimal deptTargetAmount = toDecimal(dept.get("targetAmount"));
            HrPerformanceAssignment deptAssignment = new HrPerformanceAssignment();
            deptAssignment.setTenantId(tenantId());
            deptAssignment.setObjectiveId(objectiveId);
            deptAssignment.setParentId(null);
            deptAssignment.setAssigneeType("DEPT");
            deptAssignment.setAssigneeId(deptId);
            deptAssignment.setAssigneeName(text(dept.get("deptName")));
            deptAssignment.setTargetValue(deptTargetAmount);
            deptAssignment.setActualValue(BigDecimal.ZERO);
            deptAssignment.setWeight(BigDecimal.valueOf(100));
            deptAssignment.setStatus("ACTIVE");
            assignmentMapper.insert(deptAssignment);
            Long deptAssignmentId = deptAssignment.getId();

            Map<String, Object> deptMeta = new LinkedHashMap<>();
            deptMeta.put("targetAmount", deptTargetAmount);
            deptMeta.put("actualAmount", BigDecimal.ZERO);
            if (dept.get("ownerEmployeeId") != null) {
                deptMeta.put("ownerEmployeeId", toLong(dept.get("ownerEmployeeId")));
            }
            assignmentMeta.put(String.valueOf(deptAssignmentId), deptMeta);

            for (Map<String, Object> category : asMapList(dept.get("categories"))) {
                BigDecimal weight = toDecimal(category.get("metricWeight"), BigDecimal.valueOf(100));
                BigDecimal targetAmount = toDecimal(category.get("targetAmount"));
                HrPerformanceAssignment catAssignment = new HrPerformanceAssignment();
                catAssignment.setTenantId(tenantId());
                catAssignment.setObjectiveId(objectiveId);
                catAssignment.setParentId(deptAssignmentId);
                catAssignment.setAssigneeType("DEPT");
                catAssignment.setAssigneeId(deptId);
                catAssignment.setAssigneeName(text(dept.get("deptName")));
                catAssignment.setTargetValue(targetAmount);
                catAssignment.setActualValue(BigDecimal.ZERO);
                catAssignment.setWeight(weight);
                catAssignment.setStatus("ACTIVE");
                assignmentMapper.insert(catAssignment);
                Long categoryAssignmentId = catAssignment.getId();

                Map<String, Object> categoryMeta = new LinkedHashMap<>();
                categoryMeta.put("categoryCode", text(category.get("categoryCode")));
                categoryMeta.put("categoryName", text(category.get("categoryName")));
                categoryMeta.put("metricCode", text(category.get("metricCode")));
                categoryMeta.put("metricName", text(category.get("metricName")));
                categoryMeta.put("metricUnit", text(category.get("metricUnit")));
                categoryMeta.put("metricWeight", weight);
                categoryMeta.put("metricValueType", defaultText(category.get("valueType"), "DECIMAL"));
                categoryMeta.put("metricPrecision", toInt(category.get("precision"), 2));
                categoryMeta.put("targetAmount", targetAmount);
                categoryMeta.put("actualAmount", BigDecimal.ZERO);
                categoryMeta.put("quotaSource", defaultText(category.get("quotaSource"), "MANAGER"));
                categoryMeta.put("locked", Boolean.TRUE.equals(category.get("locked")));
                assignmentMeta.put(String.valueOf(categoryAssignmentId), categoryMeta);
            }
        }

        metricConfig.put("assignmentMeta", assignmentMeta);
        updateObjectiveMetricConfig(objectiveId, metricConfig);
        writeAuditLog("hr_performance_objective", objectiveId, "CREATE", Map.of(), loadObjective(objectiveId));
        return objectiveId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveAssignmentChildren(Long parentId, HrPerformanceSplitPayload payload) {
        Map<String, Object> parent = getAssignment(parentId);
        if (parent.isEmpty()) {
            throw new IllegalArgumentException("绩效分解节点不存在");
        }
        Long objectiveId = toLong(parent.get("objectiveId"));
        List<Map<String, Object>> beforeAssignments = loadAssignmentsByParent(parentId);
        List<Map<String, Object>> children = payload == null || payload.getChildren() == null
                ? List.of()
                : payload.getChildren().stream()
                .map(item -> objectMapper.convertValue(item, MAP_TYPE))
                .map(this::mutableMap)
                .toList();
        Map<String, Object> objective = loadObjective(objectiveId);
        Map<String, Object> metricConfig = parseJsonObject(objective.get("metricConfig"));
        Map<String, Object> assignmentMeta = mutableMap(parseJsonObject(metricConfig.get("assignmentMeta")));

        List<HrPerformanceAssignment> existed = assignmentMapper.selectList(
                new LambdaQueryWrapper<HrPerformanceAssignment>()
                        .eq(HrPerformanceAssignment::getTenantId, tenantId())
                        .eq(HrPerformanceAssignment::getParentId, parentId)
                        .orderByAsc(HrPerformanceAssignment::getId));
        if (!existed.isEmpty()) {
            List<Long> existingIds = existed.stream().map(HrPerformanceAssignment::getId).toList();
            performanceResultMapper.delete(
                    new LambdaQueryWrapper<HrPerformanceResult>()
                            .eq(HrPerformanceResult::getTenantId, tenantId())
                            .in(HrPerformanceResult::getAssignmentId, existingIds));
            assignmentMapper.delete(
                    new LambdaQueryWrapper<HrPerformanceAssignment>()
                        .eq(HrPerformanceAssignment::getTenantId, tenantId())
                            .eq(HrPerformanceAssignment::getParentId, parentId));
            existingIds.forEach(id -> assignmentMeta.remove(String.valueOf(id)));
        }

        Long objectiveOwner = toLong(objective.get("ownerEmployeeId"));
        Long parentAssigneeId = toLong(parent.get("assigneeId"));
        String parentAssigneeName = text(parent.get("assigneeName"));
        for (Map<String, Object> child : children) {
            String assigneeType = defaultText(child.get("assigneeType"), "EMPLOYEE").toUpperCase(Locale.ROOT);
            Long assigneeId = "DEPT".equals(assigneeType) ? parentAssigneeId : toLong(child.get("assigneeId"));
            String assigneeName = "DEPT".equals(assigneeType) ? parentAssigneeName : text(child.get("assigneeName"));
            BigDecimal targetAmount = toDecimal(child.get("targetAmount"));
            BigDecimal weight = toDecimal(firstNonNull(child.get("metricWeight"), child.get("weight")), BigDecimal.valueOf(100));

            HrPerformanceAssignment childEntity = new HrPerformanceAssignment();
            childEntity.setTenantId(tenantId());
            childEntity.setObjectiveId(objectiveId);
            childEntity.setParentId(parentId);
            childEntity.setAssigneeType(assigneeType);
            childEntity.setAssigneeId(assigneeId);
            childEntity.setAssigneeName(assigneeName);
            childEntity.setTargetValue(targetAmount);
            childEntity.setActualValue(BigDecimal.ZERO);
            childEntity.setWeight(weight);
            childEntity.setStatus("ACTIVE");
            assignmentMapper.insert(childEntity);
            Long childId = childEntity.getId();

            Map<String, Object> meta = new LinkedHashMap<>();
            copyIfPresent(child, meta, "categoryCode", "categoryName", "metricCode", "metricName", "metricUnit", "quotaSource");
            meta.put("metricWeight", weight);
            meta.put("metricValueType", defaultText(child.get("metricValueType"), defaultText(child.get("valueType"), "DECIMAL")));
            meta.put("metricPrecision", toInt(firstNonNull(child.get("metricPrecision"), child.get("precision")), 2));
            meta.put("targetAmount", targetAmount);
            meta.put("actualAmount", BigDecimal.ZERO);
            meta.put("locked", Boolean.TRUE.equals(child.get("locked")));
            if ("DEPT".equals(assigneeType) && objectiveOwner != null) {
                meta.put("ownerEmployeeId", objectiveOwner);
            }
            assignmentMeta.put(String.valueOf(childId), meta);
        }

        metricConfig.put("assignmentMeta", assignmentMeta);
        updateObjectiveMetricConfig(objectiveId, metricConfig);
        writeAuditLog("hr_performance_assignment", parentId, "UPSERT_CHILDREN",
                Map.of("children", beforeAssignments),
                Map.of("children", loadAssignmentsByParent(parentId)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新绩效结果", diff = true, highRisk = true)
    public void updateResult(HrPerformanceResultUpdatePayload payload) {
        Long assignmentId = payload == null ? null : payload.getAssignmentId();
        BigDecimal actualAmount = payload == null ? BigDecimal.ZERO : payload.getActualAmount();
        Map<String, Object> assignment = getAssignment(assignmentId);
        if (assignment.isEmpty()) {
            throw new IllegalArgumentException("绩效分解节点不存在");
        }
        Map<String, Object> before = new LinkedHashMap<>(assignment);
        assignmentMapper.update(null,
                new LambdaUpdateWrapper<HrPerformanceAssignment>()
                        .eq(HrPerformanceAssignment::getTenantId, tenantId())
                        .eq(HrPerformanceAssignment::getId, assignmentId)
                        .set(HrPerformanceAssignment::getActualValue, actualAmount)
                        .set(HrPerformanceAssignment::getUpdateTime, LocalDateTime.now()));

        Long objectiveId = toLong(assignment.get("objectiveId"));
        Map<String, Object> objective = loadObjective(objectiveId);
        Map<String, Object> metricConfig = parseJsonObject(objective.get("metricConfig"));
        Map<String, Object> assignmentMeta = mutableMap(parseJsonObject(metricConfig.get("assignmentMeta")));
        Map<String, Object> meta = mutableMap(parseJsonObject(assignmentMeta.get(String.valueOf(assignmentId))));
        meta.put("actualAmount", actualAmount);
        assignmentMeta.put(String.valueOf(assignmentId), meta);
        metricConfig.put("assignmentMeta", assignmentMeta);
        updateObjectiveMetricConfig(objectiveId, metricConfig);
        writeAuditLog("hr_performance_assignment", assignmentId, "UPDATE_RESULT", before, getAssignment(assignmentId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DistributedLock(key = "'performance:objective:' + #objectiveId + ':submit:plan'")
    public void submitPlan(Long objectiveId) {
        HrPerformanceObjective entity = requireObjectiveEntity(objectiveId);
        if (!"DRAFT".equals(entity.getStatus()) && !"REJECTED".equals(entity.getStatus())) {
            throw new HrBusinessException("INVALID_PERFORMANCE_STATE", "仅草稿或已驳回绩效计划可提交审批");
        }
        Map<String, Object> before = toMap(entity);
        Long startUserId = resolveEmployeeUserId(entity.getOwnerEmployeeId());
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("objectiveId", entity.getId());
        variables.put("objectiveNo", entity.getObjectiveNo());
        variables.put("cycleName", entity.getCycleName());
        String token = workflowBridgeService.submitApproval(
                "HR_PERFORMANCE_PLAN",
                entity.getId(),
                entity.getObjectiveNo(),
                "hr_performance_plan",
                "绩效计划审批-" + entity.getObjectiveName(),
                startUserId,
                variables);
        objectiveMapper.update(null,
                new LambdaUpdateWrapper<HrPerformanceObjective>()
                        .eq(HrPerformanceObjective::getTenantId, tenantId())
                        .eq(HrPerformanceObjective::getId, objectiveId)
                        .set(HrPerformanceObjective::getStatus, "PLAN_APPROVING")
                        .set(HrPerformanceObjective::getPlanProcessInstanceId, token)
                        .set(HrPerformanceObjective::getUpdateBy, guardService.currentUserName())
                        .set(HrPerformanceObjective::getUpdateTime, LocalDateTime.now()));
        writeAuditLog("hr_performance_objective", objectiveId, "SUBMIT_PLAN", before, loadObjective(objectiveId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DistributedLock(key = "'performance:objective:' + #objectiveId + ':submit:result'")
    public void submitResult(Long objectiveId) {
        HrPerformanceObjective entity = requireObjectiveEntity(objectiveId);
        if (!"PLAN_APPROVED".equals(entity.getStatus()) && !"IN_PROGRESS".equals(entity.getStatus())
                && !"RESULT_REJECTED".equals(entity.getStatus())) {
            throw new HrBusinessException("INVALID_PERFORMANCE_STATE", "仅计划已批准或执行中的绩效目标可提交结果审批");
        }
        Map<String, Object> before = toMap(entity);
        Long startUserId = resolveEmployeeUserId(entity.getOwnerEmployeeId());
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("objectiveId", entity.getId());
        variables.put("objectiveNo", entity.getObjectiveNo());
        variables.put("cycleName", entity.getCycleName());
        String token = workflowBridgeService.submitApproval(
                "HR_PERFORMANCE_RESULT",
                entity.getId(),
                entity.getObjectiveNo(),
                "hr_performance_result",
                "绩效结果审批-" + entity.getObjectiveName(),
                startUserId,
                variables);
        objectiveMapper.update(null,
                new LambdaUpdateWrapper<HrPerformanceObjective>()
                        .eq(HrPerformanceObjective::getTenantId, tenantId())
                        .eq(HrPerformanceObjective::getId, objectiveId)
                        .set(HrPerformanceObjective::getStatus, "RESULT_APPROVING")
                        .set(HrPerformanceObjective::getResultProcessInstanceId, token)
                        .set(HrPerformanceObjective::getUpdateBy, guardService.currentUserName())
                        .set(HrPerformanceObjective::getUpdateTime, LocalDateTime.now()));
        writeAuditLog("hr_performance_objective", objectiveId, "SUBMIT_RESULT", before, loadObjective(objectiveId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createSalaryAdjustment(Long objectiveId, HrPerformanceSalaryAdjustmentRequest payload) {
        guardService.assertSensitiveCompWriteAllowed("hr_performance_salary_adjustment");
        Long employeeId = payload == null ? null : payload.getEmployeeId();
        if (employeeId == null) {
            throw new IllegalArgumentException("employeeId不能为空");
        }
        BigDecimal afterTotal = payload.getAfterTotal() == null ? BigDecimal.ZERO : payload.getAfterTotal();
        BigDecimal beforeTotal = queryEmployeeSalary(employeeId);
        BigDecimal adjustmentAmount = afterTotal.subtract(beforeTotal);
        String reason = defaultText(payload.getAdjustmentReason(), "绩效结果调薪");
        LocalDate effectiveDate = LocalDate.parse(defaultText(payload.getEffectiveDate(), LocalDate.now().toString()));

        HrCompChange compChange = new HrCompChange();
        compChange.setTenantId(tenantId());
        compChange.setChangeNo("HRCG" + System.currentTimeMillis());
        compChange.setEmployeeId(employeeId);
        compChange.setChangeType("PERFORMANCE");
        compChange.setBeforeTotal(beforeTotal);
        compChange.setAfterTotal(afterTotal);
        compChange.setChangeAmount(adjustmentAmount);
        compChange.setEffectiveDate(effectiveDate);
        compChange.setReason(reason);
        compChange.setStatus("DRAFT");
        String operatorName = guardService.currentUserName();
        compChange.setCreateBy(operatorName);
        compChange.setUpdateBy(operatorName);
        compChange.setDeleted(0);
        compChangeMapper.insert(compChange);

        HrPerformanceSalaryAdjustment adjustment = new HrPerformanceSalaryAdjustment();
        adjustment.setTenantId(tenantId());
        adjustment.setObjectiveId(objectiveId);
        adjustment.setEmployeeId(employeeId);
        adjustment.setCompChangeId(compChange.getId());
        adjustment.setAdjustmentAmount(adjustmentAmount);
        adjustment.setReason(reason);
        adjustment.setStatus("DRAFT");
        performanceSalaryAdjustmentMapper.insert(adjustment);

        Long adjustmentId = adjustment.getId();
        writeAuditLog("hr_performance_salary_adjustment", adjustmentId, "CREATE", Map.of(), toMap(adjustment));
        return adjustmentId;
    }

    @Override
    public List<HrPerformanceSalaryAdjustmentVO> listSalaryAdjustments(HrPerformanceCommonQueryDTO query) {
        return performanceSalaryAdjustmentMapper.selectAdjustmentList(
                        tenantId(),
                        query == null ? null : query.getObjectiveId(),
                        query == null ? null : query.getEmployeeId(),
                        query == null ? null : query.getStatus()).stream()
                .map(row -> objectMapper.convertValue(row, HrPerformanceSalaryAdjustmentVO.class))
                .map(vo -> guardService.maskIfNotPrivileged(vo, HrPerformanceSalaryAdjustmentVO.class))
                .toList();
    }

    @Override
    public List<HrPerformanceInterviewVO> listInterviews(HrPerformanceCommonQueryDTO query) {
        return interviewMapper.selectInterviewList(
                        tenantId(),
                        query == null ? null : query.getObjectiveId(),
                        query == null ? null : query.getEmployeeId(),
                        query == null ? null : query.getStatus()).stream()
                .map(row -> objectMapper.convertValue(row, HrPerformanceInterviewVO.class))
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createInterview(HrPerformanceInterviewPayload payload) {
        if (payload == null || payload.getEvaluateeId() == null) {
            throw new HrBusinessException("INVALID_INTERVIEW", "绩效面谈被面谈员工不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String operatorName = guardService.currentUserName();
        HrPerformanceInterview entity = new HrPerformanceInterview();
        entity.setTenantId(tenantId());
        entity.setObjectiveId(payload.getObjectiveId());
        entity.setResultId(payload.getResultId());
        entity.setEvaluateeId(payload.getEvaluateeId());
        entity.setEvaluateeName(payload.getEvaluateeName());
        entity.setInterviewerId(payload.getInterviewerId());
        entity.setInterviewerName(payload.getInterviewerName());
        entity.setHrObserverId(payload.getHrObserverId());
        entity.setHrObserverName(payload.getHrObserverName());
        entity.setInterviewTime(payload.getInterviewTime());
        entity.setLocation(payload.getLocation());
        entity.setDurationMinutes(payload.getDurationMinutes());
        entity.setConsensus(payload.getConsensus());
        entity.setImprovementItems(payload.getImprovementItems());
        entity.setEmployeeFeedback(payload.getEmployeeFeedback());
        entity.setManagerComment(payload.getManagerComment());
        entity.setAttachmentUrls(payload.getAttachmentUrls());
        entity.setStatus(StringUtils.hasText(payload.getStatus()) ? payload.getStatus() : "DRAFT");
        entity.setDeleted(0);
        entity.setVersion(0);
        entity.setCreateBy(operatorName);
        entity.setUpdateBy(operatorName);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        interviewMapper.insert(entity);
        guardService.writeAuditLog("hr_performance_interview", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateInterview(Long id, HrPerformanceInterviewPayload payload) {
        HrPerformanceInterview existing = requireInterview(id);
        if (payload.getInterviewTime() != null) {
            existing.setInterviewTime(payload.getInterviewTime());
        }
        if (payload.getLocation() != null) {
            existing.setLocation(payload.getLocation());
        }
        if (payload.getDurationMinutes() != null) {
            existing.setDurationMinutes(payload.getDurationMinutes());
        }
        if (payload.getConsensus() != null) {
            existing.setConsensus(payload.getConsensus());
        }
        if (payload.getImprovementItems() != null) {
            existing.setImprovementItems(payload.getImprovementItems());
        }
        if (payload.getEmployeeFeedback() != null) {
            existing.setEmployeeFeedback(payload.getEmployeeFeedback());
        }
        if (payload.getManagerComment() != null) {
            existing.setManagerComment(payload.getManagerComment());
        }
        if (payload.getAttachmentUrls() != null) {
            existing.setAttachmentUrls(payload.getAttachmentUrls());
        }
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        interviewMapper.updateById(existing);
        guardService.writeAuditLog("hr_performance_interview", id, "UPDATE", null, existing);
    }

    @Override
    @Audit(name = "删除绩效面谈记录", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteInterview(Long id) {
        HrPerformanceInterview existing = requireInterview(id);
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        interviewMapper.updateById(existing);
        guardService.writeAuditLog("hr_performance_interview", id, "DELETE", existing, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmInterview(Long id) {
        HrPerformanceInterview existing = requireInterview(id);
        existing.setStatus("CONFIRMED");
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        interviewMapper.updateById(existing);
        guardService.writeAuditLog("hr_performance_interview", id, "CONFIRM", null, existing);
    }

    private HrPerformanceObjective requireObjectiveEntity(Long id) {
        HrPerformanceObjective entity = id == null ? null : objectiveMapper.selectById(id);
        if (entity == null || Integer.valueOf(1).equals(entity.getDeleted())
                || !tenantId().equals(entity.getTenantId())) {
            throw new HrBusinessException("OBJECTIVE_NOT_FOUND", "绩效目标不存在：" + id);
        }
        return entity;
    }

    private HrPerformanceInterview requireInterview(Long id) {
        HrPerformanceInterview entity = id == null ? null : interviewMapper.selectById(id);
        if (entity == null || Integer.valueOf(1).equals(entity.getDeleted())
                || !tenantId().equals(entity.getTenantId())) {
            throw new HrBusinessException("INTERVIEW_NOT_FOUND", "绩效面谈记录不存在：" + id);
        }
        return entity;
    }

    private Long resolveEmployeeUserId(Long employeeId) {
        if (employeeId != null) {
            HrEmployee employee = employeeMapper.selectById(employeeId);
            if (employee != null && employee.getUserId() != null) {
                return employee.getUserId();
            }
        }
        return UserContext.getUserId();
    }

    private Map<String, Object> normalizeObjectiveRow(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>(row);
        Map<String, Object> metricConfig = parseJsonObject(result.get("metricConfig"));
        result.put("totalTargetAmount", toDecimal(metricConfig.get("totalTargetAmount")));
        result.put("scoreCap", toDecimal(metricConfig.get("scoreCap"), BigDecimal.valueOf(120)));
        result.put("categoryCodes", normalizeStringList(metricConfig.get("categoryCodes")));
        result.put("categoryDefinitions", asMapList(metricConfig.get("categoryDefinitions")));
        result.put("metrics", normalizeMetrics(asMapList(metricConfig.get("metrics"))));
        result.put("status", normalizeObjectiveStatus(text(result.get("status"))));
        enrichObjectiveOwnerFields(result);

        Long objectiveId = toLong(result.get("id"));
        List<Map<String, Object>> assignments = assignmentMapper.selectList(
                        new LambdaQueryWrapper<HrPerformanceAssignment>()
                            .eq(HrPerformanceAssignment::getTenantId, tenantId())
                                .eq(HrPerformanceAssignment::getObjectiveId, objectiveId))
                .stream()
                .map(this::toMap)
                .toList();
        Map<String, Object> assignmentMeta = parseJsonObject(metricConfig.get("assignmentMeta"));
        List<Map<String, Object>> results = performanceResultMapper.selectList(
                        new LambdaQueryWrapper<HrPerformanceResult>()
                                .eq(HrPerformanceResult::getTenantId, tenantId())
                                .eq(HrPerformanceResult::getObjectiveId, objectiveId))
                .stream()
                .map(this::toMap)
                .toList();
        List<Map<String, Object>> tree = buildAssignmentTree(assignments, results, assignmentMeta);
        result.put("assignments", tree);
        result.put("leafTaskCount", countLeafTasks(tree));
        result.put("completionRate", completionRateOfTree(tree));
        result.put("actualAmount", actualAmountOfTree(tree));
        result.putAll(summarizeObjectiveScore(tree, results));
        return result;
    }

    private void enrichObjectiveOwnerFields(Map<String, Object> result) {
        Long ownerEmployeeId = toLong(result.get("ownerEmployeeId"));
        if (ownerEmployeeId == null) {
            return;
        }
        HrEmployee employee = employeeMapper.selectById(ownerEmployeeId);
        if (employee == null) {
            return;
        }
        result.put("deptId", employee.getDeptId());
        result.put("ownerUserId", employee.getUserId());
    }

    private List<Map<String, Object>> buildAssignmentTree(List<Map<String, Object>> rows,
                                                          List<Map<String, Object>> results,
                                                          Map<String, Object> assignmentMeta) {
        Map<Long, Map<String, Object>> resultByAssignment = results.stream()
                .collect(Collectors.toMap(
                        item -> toLong(item.get("assignmentId")),
                        item -> item,
                        (left, right) -> right,
                        LinkedHashMap::new
                ));
        Map<Long, Map<String, Object>> byId = new LinkedHashMap<>();
        for (Map<String, Object> row : rows.stream().sorted(Comparator.comparing(item -> toLong(item.get("id")))).toList()) {
            Map<String, Object> node = new LinkedHashMap<>(row);
            Long id = toLong(node.get("id"));
            Map<String, Object> meta = parseJsonObject(assignmentMeta.get(String.valueOf(id)));
            mergeMeta(node, meta);
            BigDecimal targetAmount = firstDecimal(node.get("targetAmount"), node.get("targetValue"), BigDecimal.ZERO);
            BigDecimal actualAmount = firstDecimal(node.get("actualAmount"), node.get("actualValue"), BigDecimal.ZERO);
            node.put("targetAmount", targetAmount);
            node.put("targetValue", targetAmount);
            node.put("actualAmount", actualAmount);
            node.put("actualValue", actualAmount);
            node.put("metricWeight", toDecimal(firstNonNull(node.get("metricWeight"), node.get("weight")), BigDecimal.valueOf(100)));
            node.put("metricPrecision", toInt(node.get("metricPrecision"), 2));
            node.put("metricValueType", defaultText(node.get("metricValueType"), "DECIMAL"));
            node.put("children", new ArrayList<Map<String, Object>>());
            Map<String, Object> result = resultByAssignment.get(id);
            if (result != null) {
                node.put("score", toDecimal(result.get("score")));
                node.put("grade", text(result.get("grade")));
                node.put("summary", text(result.get("summary")));
            }
            node.put("completionRate", calculateCompletionRate(targetAmount, actualAmount));
            byId.put(id, node);
        }

        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> node : byId.values()) {
            Long parentId = toLong(node.get("parentId"));
            if (parentId == null) {
                roots.add(node);
                continue;
            }
            Map<String, Object> parent = byId.get(parentId);
            if (parent == null) {
                roots.add(node);
                continue;
            }
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> children = (List<Map<String, Object>>) parent.get("children");
            children.add(node);
        }
        refreshAggregateFields(roots);
        return roots;
    }

    private void refreshAggregateFields(List<Map<String, Object>> nodes) {
        for (Map<String, Object> node : nodes) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> children = (List<Map<String, Object>>) node.get("children");
            if (children != null && !children.isEmpty()) {
                refreshAggregateFields(children);
                if (!"EMPLOYEE".equals(text(node.get("assigneeType")).toUpperCase(Locale.ROOT))) {
                    BigDecimal targetAmount = children.stream()
                            .map(item -> toDecimal(item.get("targetAmount")))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    BigDecimal actualAmount = children.stream()
                            .map(item -> toDecimal(item.get("actualAmount")))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    node.put("targetAmount", targetAmount);
                    node.put("targetValue", targetAmount);
                    node.put("actualAmount", actualAmount);
                    node.put("actualValue", actualAmount);
                    node.put("completionRate", calculateCompletionRate(targetAmount, actualAmount));
                }
            }
        }
    }

    private Map<String, Object> summarizeObjectiveScore(List<Map<String, Object>> tree, List<Map<String, Object>> results) {
        List<Map<String, Object>> leafNodes = new ArrayList<>();
        collectLeafNodes(tree, leafNodes);
        BigDecimal score = BigDecimal.ZERO;
        if (!results.isEmpty()) {
            score = results.stream()
                    .map(item -> toDecimal(item.get("score")))
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(BigDecimal.valueOf(results.size()), 2, RoundingMode.HALF_UP);
        } else if (!leafNodes.isEmpty()) {
            score = BigDecimal.valueOf(completionRateOfTree(tree)).setScale(2, RoundingMode.HALF_UP);
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("score", score);
        summary.put("grade", gradeOfScore(score));
        return summary;
    }

    private int countLeafTasks(List<Map<String, Object>> tree) {
        List<Map<String, Object>> leafNodes = new ArrayList<>();
        collectLeafNodes(tree, leafNodes);
        return leafNodes.size();
    }

    private void collectLeafNodes(List<Map<String, Object>> nodes, List<Map<String, Object>> output) {
        for (Map<String, Object> node : nodes) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> children = (List<Map<String, Object>>) node.get("children");
            if (children == null || children.isEmpty()) {
                if ("EMPLOYEE".equals(text(node.get("assigneeType")).toUpperCase(Locale.ROOT))) {
                    output.add(node);
                }
                continue;
            }
            collectLeafNodes(children, output);
        }
    }

    private double completionRateOfTree(List<Map<String, Object>> tree) {
        List<Map<String, Object>> leafNodes = new ArrayList<>();
        collectLeafNodes(tree, leafNodes);
        BigDecimal totalWeight = BigDecimal.ZERO;
        BigDecimal totalScore = BigDecimal.ZERO;
        for (Map<String, Object> leaf : leafNodes) {
            BigDecimal weight = toDecimal(leaf.get("metricWeight"), BigDecimal.valueOf(100));
            BigDecimal target = toDecimal(leaf.get("targetAmount"));
            BigDecimal actual = toDecimal(leaf.get("actualAmount"));
            if (weight.compareTo(BigDecimal.ZERO) <= 0 || target.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal rate = actual.multiply(BigDecimal.valueOf(100)).divide(target, 4, RoundingMode.HALF_UP);
            totalWeight = totalWeight.add(weight);
            totalScore = totalScore.add(rate.multiply(weight));
        }
        if (totalWeight.compareTo(BigDecimal.ZERO) <= 0) {
            return 0D;
        }
        return totalScore.divide(totalWeight, 2, RoundingMode.HALF_UP).doubleValue();
    }

    private BigDecimal actualAmountOfTree(List<Map<String, Object>> tree) {
        return tree.stream()
                .map(item -> toDecimal(item.get("actualAmount")))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Map<String, Object> getObjective(Long id) {
        Map<String, Object> raw = loadObjective(id);
        return raw.isEmpty() ? raw : normalizeObjectiveRow(raw);
    }

    private Map<String, Object> loadObjective(Long id) {
        HrPerformanceObjective entity = objectiveMapper.selectPage(new Page<>(1, 1, false),
                new LambdaQueryWrapper<HrPerformanceObjective>()
                        .eq(HrPerformanceObjective::getTenantId, tenantId())
                        .eq(HrPerformanceObjective::getId, id)
                        .eq(HrPerformanceObjective::getDeleted, 0))
                .getRecords().stream().findFirst().orElse(null);
        return entity == null ? Map.of() : toMap(entity);
    }

    private void updateObjectiveMetricConfig(Long objectiveId, Map<String, Object> metricConfig) {
        int updated = objectiveMapper.updateMetricConfig(
                tenantId(),
                objectiveId,
                objectMapper.valueToTree(metricConfig),
                LocalDateTime.now());
        if (updated <= 0) {
            throw new IllegalStateException("绩效目标指标配置更新失败: objectiveId=" + objectiveId);
        }
    }

    private Map<String, Object> getAssignment(Long id) {
        if (id == null) {
            return Map.of();
        }
        HrPerformanceAssignment entity = assignmentMapper.selectPage(new Page<>(1, 1, false),
                new LambdaQueryWrapper<HrPerformanceAssignment>()
                        .eq(HrPerformanceAssignment::getTenantId, tenantId())
                        .eq(HrPerformanceAssignment::getId, id))
                .getRecords().stream().findFirst().orElse(null);
        return entity == null ? Map.of() : toMap(entity);
    }

    private List<Map<String, Object>> loadAssignmentsByParent(Long parentId) {
        return assignmentMapper.selectList(
                        new LambdaQueryWrapper<HrPerformanceAssignment>()
                                .eq(HrPerformanceAssignment::getTenantId, tenantId())
                                .eq(HrPerformanceAssignment::getParentId, parentId)
                                .orderByAsc(HrPerformanceAssignment::getId))
                .stream()
                .map(this::toMap)
                .toList();
    }

    private BigDecimal queryEmployeeSalary(Long employeeId) {
        HrEmployeeComp latest = employeeCompMapper.selectLatestByEmployee(employeeId);
        if (latest == null || latest.getTotalSalary() == null) {
            return BigDecimal.ZERO;
        }
        return latest.getTotalSalary();
    }

    private void writeAuditLog(String tableName,
                               Long businessId,
                               String operationType,
                               Map<String, Object> before,
                               Map<String, Object> after) {
        try {
            auditLogMapper.insertLog(
                    tenantId(),
                    tableName,
                    businessId,
                    operationType,
                    UserContext.getUserId(),
                    UserContext.getUserName(),
                    writeJson(before == null ? Map.of() : before),
                    writeJson(after == null ? Map.of() : after));
        } catch (Exception ignored) {
        }
    }

    private Map<String, Object> toMap(Object value) {
        return objectMapper.convertValue(value, MAP_TYPE);
    }

    private List<Long> currentVisibleDeptIds() {
        Integer dsType = UserContext.getDsType();
        if (dsType == null || dsType == 0 || isAdmin()) {
            return null;
        }
        if (dsType == 4) {
            Long userId = UserContext.getUserId();
            if (userId == null) {
                return List.of();
            }
            return employeeMapper.selectList(new LambdaQueryWrapper<HrEmployee>()
                            .eq(HrEmployee::getTenantId, tenantId())
                            .eq(HrEmployee::getDeleted, 0)
                            .eq(HrEmployee::getUserId, userId))
                    .stream()
                    .map(HrEmployee::getDeptId)
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .toList();
        }
        List<Long> deptIds = UserContext.getDsDeptIds();
        return deptIds == null ? List.of() : deptIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
    }

    private boolean isAdmin() {
        return UserContext.getRoles() != null
                && UserContext.getRoles().stream().anyMatch(role -> "admin".equalsIgnoreCase(role));
    }

    private Map<String, Object> parseJsonObject(Object value) {
        if (value == null) {
            return Map.of();
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((k, v) -> result.put(String.valueOf(k), v));
            return result;
        }
        if (value instanceof JsonNode node) {
            return objectMapper.convertValue(node, MAP_TYPE);
        }
        try {
            return objectMapper.readValue(String.valueOf(value), MAP_TYPE);
        } catch (JsonProcessingException ex) {
            return Map.of();
        }
    }

    private List<Map<String, Object>> asMapList(Object value) {
        if (value == null) {
            return List.of();
        }
        if (value instanceof Collection<?> collection) {
            List<Map<String, Object>> result = new ArrayList<>();
            for (Object item : collection) {
                result.add(mutableMap(parseJsonObject(item)));
            }
            return result;
        }
        if (value instanceof JsonNode node && node.isArray()) {
            List<Map<String, Object>> result = new ArrayList<>();
            node.forEach(child -> result.add(mutableMap(parseJsonObject(child))));
            return result;
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return objectMapper.readValue(text, LIST_MAP_TYPE).stream().map(this::mutableMap).toList();
            } catch (JsonProcessingException ex) {
                return List.of();
            }
        }
        return List.of();
    }

    private List<Map<String, Object>> normalizeMetrics(List<Map<String, Object>> metrics) {
        return metrics.stream().map(item -> {
            Map<String, Object> metric = mutableMap(item);
            if (!metric.containsKey("metricWeight") && metric.containsKey("weight")) {
                metric.put("metricWeight", metric.get("weight"));
            }
            if (!metric.containsKey("metricCode") && metric.containsKey("metric")) {
                metric.put("metricCode", metric.get("metric"));
            }
            if (!metric.containsKey("metricName") && metric.containsKey("metric")) {
                metric.put("metricName", metric.get("metric"));
            }
            metric.putIfAbsent("metricUnit", "%");
            metric.putIfAbsent("valueType", "PERCENT");
            metric.putIfAbsent("precision", 2);
            return metric;
        }).toList();
    }

    private List<String> normalizeStringList(Object value) {
        if (value == null) {
            return List.of();
        }
        if (value instanceof Collection<?> collection) {
            return collection.stream().map(String::valueOf).filter(StringUtils::hasText).toList();
        }
        if (value instanceof JsonNode node && node.isArray()) {
            List<String> result = new ArrayList<>();
            node.forEach(child -> {
                String text = child.asText();
                if (StringUtils.hasText(text)) {
                    result.add(text);
                }
            });
            return result;
        }
        String text = text(value);
        if (!StringUtils.hasText(text)) {
            return List.of();
        }
        if (text.startsWith("[") && text.endsWith("]")) {
            try {
                return objectMapper.readValue(text, new TypeReference<List<String>>() {});
            } catch (JsonProcessingException ex) {
                return List.of();
            }
        }
        return List.of(text);
    }

    private Map<String, Object> mutableMap(Map<String, Object> source) {
        return new LinkedHashMap<>(source);
    }

    private void mergeMeta(Map<String, Object> target, Map<String, Object> meta) {
        for (Map.Entry<String, Object> entry : meta.entrySet()) {
            target.putIfAbsent(entry.getKey(), entry.getValue());
        }
    }

    private void copyIfPresent(Map<String, Object> source, Map<String, Object> target, String... keys) {
        for (String key : keys) {
            Object value = source.get(key);
            if (value != null && StringUtils.hasText(String.valueOf(value))) {
                target.put(key, value);
            }
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("JSON序列化失败", e);
        }
    }

    private String requireText(Object value, String fieldName) {
        String text = text(value);
        if (!StringUtils.hasText(text)) {
            throw new IllegalArgumentException(fieldName + "不能为空");
        }
        return text;
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private String defaultText(Object value, String fallback) {
        String text = text(value);
        return StringUtils.hasText(text) ? text : fallback;
    }

    private Object firstNonNull(Object first, Object second) {
        return first != null ? first : second;
    }

    private Long resolveOwnerEmployeeId(List<Map<String, Object>> departmentAssignments) {
        for (Map<String, Object> item : departmentAssignments) {
            Long ownerEmployeeId = toLong(item.get("ownerEmployeeId"));
            if (ownerEmployeeId != null) {
                return ownerEmployeeId;
            }
        }
        return null;
    }

    private Long toLong(Object value) {
        if (value == null || !StringUtils.hasText(String.valueOf(value))) {
            return null;
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Long tenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            tenantId = UserContext.getTenantId();
        }
        if (tenantId == null) {
            throw new HrBusinessException("UNAUTHORIZED", "租户上下文缺失");
        }
        return tenantId;
    }

    private int toInt(Object value, int fallback) {
        if (value == null || !StringUtils.hasText(String.valueOf(value))) {
            return fallback;
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private BigDecimal toDecimal(Object value) {
        return toDecimal(value, BigDecimal.ZERO);
    }

    private BigDecimal toDecimal(Object value, BigDecimal fallback) {
        if (value == null || !StringUtils.hasText(String.valueOf(value))) {
            return fallback;
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private BigDecimal firstDecimal(Object first, Object second, BigDecimal fallback) {
        BigDecimal firstValue = toDecimal(first, null);
        if (firstValue != null) {
            return firstValue;
        }
        BigDecimal secondValue = toDecimal(second, null);
        return secondValue == null ? fallback : secondValue;
    }

    private double calculateCompletionRate(BigDecimal targetAmount, BigDecimal actualAmount) {
        if (targetAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return 0D;
        }
        return actualAmount.multiply(BigDecimal.valueOf(100))
                .divide(targetAmount, 2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private String gradeOfScore(BigDecimal score) {
        if (score.compareTo(BigDecimal.valueOf(95)) >= 0) {
            return "A";
        }
        if (score.compareTo(BigDecimal.valueOf(85)) >= 0) {
            return "B+";
        }
        if (score.compareTo(BigDecimal.valueOf(75)) >= 0) {
            return "B";
        }
        if (score.compareTo(BigDecimal.valueOf(60)) >= 0) {
            return "C";
        }
        return "D";
    }

    private String normalizeObjectiveStatus(String status) {
        String value = defaultText(status, "DRAFT").toUpperCase(Locale.ROOT);
        return switch (value) {
            case "APPROVING" -> "PLAN_APPROVING";
            case "APPROVED" -> "PLAN_APPROVED";
            default -> value;
        };
    }
}
