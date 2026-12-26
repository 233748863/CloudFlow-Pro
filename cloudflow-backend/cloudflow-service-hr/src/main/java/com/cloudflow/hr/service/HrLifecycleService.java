package com.cloudflow.hr.service;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.redis.config.RuntimeSysConfigService;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.client.AuthServiceClient;
import com.cloudflow.hr.client.dto.UserUpdateDTO;
import com.cloudflow.hr.domain.dto.HrLifecycleApplicationPayload;
import com.cloudflow.hr.domain.dto.HrLifecycleStatusChangePayload;
import com.cloudflow.hr.domain.dto.HrLifecycleTaskPayload;
import com.cloudflow.hr.domain.dto.lifecycle.HrLifecycleCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrLifecycleApplication;
import com.cloudflow.hr.domain.entity.HrLifecycleDetail;
import com.cloudflow.hr.domain.entity.HrLifecycleTask;
import com.cloudflow.hr.domain.entity.HrPosition;
import com.cloudflow.hr.domain.vo.HrEmployeeSummaryVO;
import com.cloudflow.hr.domain.vo.lifecycle.HrLifecycleApplicationVO;
import com.cloudflow.hr.domain.vo.lifecycle.HrLifecycleDetailVO;
import com.cloudflow.hr.domain.vo.lifecycle.HrLifecycleTaskVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrLifecycleApplicationMapper;
import com.cloudflow.hr.mapper.HrLifecycleDetailMapper;
import com.cloudflow.hr.mapper.HrLifecycleTaskMapper;
import com.cloudflow.hr.mapper.HrPositionMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class HrLifecycleService {

    private static final Set<String> RESIGNATION_EFFECTIVE_STATUSES = Set.of("EFFECTIVE", "COMPLETED");
    private static final Set<String> FINAL_STATUSES = Set.of("EFFECTIVE", "COMPLETED");

    private final HrLifecycleApplicationMapper applicationMapper;
    private final HrLifecycleDetailMapper detailMapper;
    private final HrLifecycleTaskMapper taskMapper;
    private final HrEmployeeMapper employeeMapper;
    private final HrPositionMapper positionMapper;
    private final HrOrgDirectoryService orgDirectoryService;
    private final HrOrganizationService organizationService;
    private final HrDomainGuardService guardService;
    private final HrWorkflowBridgeService workflowBridgeService;
    private final RuntimeSysConfigService runtimeSysConfigService;
    private final HrViewSupport viewSupport;
    private final HrEventPublisher hrEventPublisher;
    private final AuthServiceClient authServiceClient;
    private final IHrIntegrationQueryService employeeDirectory;
    private final ObjectProvider<HrEmployeeOnboardingService> onboardingServiceProvider;
    private final ObjectMapper objectMapper;

    public List<HrLifecycleApplicationVO> listApplications(HrLifecycleCommonQueryDTO query) {
        long tenantId = currentTenantId();
        List<HrLifecycleApplication> apps = applicationMapper.selectListByCondition(tenantId, query);
        return enrichBatch(tenantId, apps);
    }

    public HrLifecycleApplicationVO getApplication(Long id) {
        long tenantId = currentTenantId();
        HrLifecycleApplication app = requireApplication(tenantId, id);
        return enrichBatch(tenantId, List.of(app)).get(0);
    }

    /**
     * 按候选人 + 类型查询首条生命周期申请 ID（HR 招聘 Offer → 入职转换内部使用）。
     */
    public Long findApplicationIdByCandidate(Long candidateId, String type) {
        if (candidateId == null) {
            return null;
        }
        return applicationMapper.selectFirstIdByCandidateAndType(currentTenantId(), candidateId, type);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createApplication(HrLifecycleApplicationPayload payload) {
        Map<String, Object> raw = payload == null ? Map.of() : toRawMap(payload);
        return createApplication(payload, raw);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createApplication(HrLifecycleApplicationPayload payload, Map<String, Object> detailPayload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "申请参数不能为空");
        }
        long tenantId = currentTenantId();
        String type = normalizeType(payload.getType());
        String status = StringUtils.hasText(payload.getStatus()) ? payload.getStatus().trim().toUpperCase(Locale.ROOT) : "DRAFT";
        if ("RESIGNATION".equals(type) && !"DRAFT".equals(status)) {
            throw new HrBusinessException("离职申请须从草稿提交审批");
        }

        HrLifecycleApplication entity = new HrLifecycleApplication();
        entity.setTenantId(tenantId);
        entity.setApplicationNo(StringUtils.hasText(payload.getApplicationNo())
                ? payload.getApplicationNo().trim() : nextApplicationNo());
        entity.setType(type);
        entity.setEmployeeId(payload.getEmployeeId());
        entity.setCandidateId(payload.getCandidateId());
        entity.setName(payload.getName());
        entity.setDeptId(payload.getDeptId());
        entity.setPostId(payload.getPostId());
        entity.setPositionId(payload.getPositionId());
        entity.setEffectiveDate(payload.getEffectiveDate());
        entity.setStatus(status);
        entity.setRemark(payload.getRemark());
        entity.setDeleted(0);
        entity.setVersion(0);
        String operator = guardService.currentUserName();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);

        Map<String, Object> detail = extractDetailPayload(payload, detailPayload);
        validateSuccessor(tenantId, entity, detail);

        applicationMapper.insert(entity);
        saveLifecycleDetail(tenantId, entity.getId(), type, detail);
        createLifecycleTasks(tenantId, entity.getId(), type, entity.getEffectiveDate());
        guardService.writeAuditLog("hr_lifecycle_application", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    public String nextApplicationNo() {
        return viewSupport.nextNo("HRLC");
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateApplication(Long id, HrLifecycleApplicationPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "申请参数不能为空");
        }
        long tenantId = currentTenantId();
        HrLifecycleApplication current = lockApplication(tenantId, id);
        HrLifecycleApplication before = objectMapper.convertValue(current, HrLifecycleApplication.class);
        Map<String, Object> detailPatch = extractDetailPayload(payload, toRawMap(payload));
        boolean isResign = "RESIGNATION".equalsIgnoreCase(current.getType());
        boolean patchResign = "RESIGNATION".equalsIgnoreCase(payload.getType());

        if (isResign || patchResign) {
            if (!isResign || !Set.of("DRAFT", "APPROVING", "APPROVED", "ACCEPTED", "REJECTED").contains(current.getStatus())) {
                throw new HrBusinessException("已生效离职申请不能修改，其他类型申请不能改为离职");
            }
            if (payload.getType() != null && !Objects.equals(payload.getType(), current.getType())) {
                throw new HrBusinessException("离职员工及申请类型不能替换，状态须通过审批操作变更");
            }
            if (payload.getEmployeeId() != null && !Objects.equals(payload.getEmployeeId(), current.getEmployeeId())) {
                throw new HrBusinessException("离职员工及申请类型不能替换，状态须通过审批操作变更");
            }
            if (payload.getStatus() != null && !Objects.equals(payload.getStatus(), current.getStatus())) {
                throw new HrBusinessException("离职员工及申请类型不能替换，状态须通过审批操作变更");
            }
            if (detailPatch.containsKey("successorUserId") && payload.getVersion() == null) {
                throw new HrBusinessException("变更接任人须提供当前申请版本，请刷新后重试");
            }
        }
        if (payload.getVersion() != null && !Objects.equals(payload.getVersion(), current.getVersion())) {
            throw new HrBusinessException("申请已被修改，请刷新后重试；未保存输入仍保留");
        }

        if (payload.getName() != null) {
            current.setName(payload.getName());
        }
        if (payload.getDeptId() != null) {
            current.setDeptId(payload.getDeptId());
        }
        if (payload.getPostId() != null) {
            current.setPostId(payload.getPostId());
        }
        if (payload.getPositionId() != null) {
            current.setPositionId(payload.getPositionId());
        }
        if (payload.getEffectiveDate() != null) {
            current.setEffectiveDate(payload.getEffectiveDate());
        }
        if (payload.getRemark() != null) {
            current.setRemark(payload.getRemark());
        }

        Map<String, Object> detail = new LinkedHashMap<>(readLifecycleDetail(tenantId, id));
        detail.putAll(detailPatch);
        validateSuccessor(tenantId, current, detail);

        current.setUpdateBy(guardService.currentUserName());
        current.setUpdateTime(LocalDateTime.now());
        if (applicationMapper.updateById(current) != 1) {
            throw new HrBusinessException("CONFLICT", "申请已被并发修改，请刷新后重试");
        }
        saveLifecycleDetail(tenantId, id, current.getType(), detail);
        guardService.writeAuditLog("hr_lifecycle_application", id, "UPDATE", before, current);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeLifecycleStatus(Long id, String action, HrLifecycleStatusChangePayload payload) {
        long tenantId = currentTenantId();
        HrLifecycleApplication application = lockApplication(tenantId, id);
        String currentStatus = application.getStatus() == null ? "" : application.getStatus().toUpperCase(Locale.ROOT);
        String operation = action == null ? "" : action.trim().toLowerCase(Locale.ROOT);

        if ("approve".equals(operation) || "reject".equals(operation)) {
            throw new HrBusinessException("WORKFLOW_REQUIRED", "生命周期申请审批结果必须由工作流待办产生，禁止直接变更状态");
        }

        if ("submit".equals(operation)) {
            handleSubmit(tenantId, application, currentStatus);
            return;
        }
        if ("cancel".equals(operation)) {
            handleCancel(tenantId, application, currentStatus, payload);
            return;
        }
        if ("complete".equals(operation) || "effective".equals(operation)) {
            handleCompleteOrEffective(tenantId, application, currentStatus, payload);
            return;
        }
        throw new HrBusinessException("UNSUPPORTED_ACTION", "不支持的生命周期操作：" + action);
    }

    public List<HrLifecycleDetailVO> listDetails(Long applicationId) {
        long tenantId = currentTenantId();
        requireApplication(tenantId, applicationId);
        List<HrLifecycleDetail> rows = detailMapper.selectByApplicationId(tenantId, applicationId);
        List<HrLifecycleDetailVO> result = new ArrayList<>(rows.size());
        for (HrLifecycleDetail row : rows) {
            result.add(objectMapper.convertValue(row, HrLifecycleDetailVO.class));
        }
        return result;
    }

    public List<HrLifecycleTaskVO> listTasks(Long applicationId) {
        long tenantId = currentTenantId();
        requireApplication(tenantId, applicationId);
        List<HrLifecycleTask> rows = taskMapper.selectByApplicationId(tenantId, applicationId);
        List<HrLifecycleTaskVO> result = new ArrayList<>(rows.size());
        for (HrLifecycleTask row : rows) {
            result.add(objectMapper.convertValue(row, HrLifecycleTaskVO.class));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public void completeTask(Long id, HrLifecycleTaskPayload payload) {
        long tenantId = currentTenantId();
        HrLifecycleTask task = taskMapper.selectScopedById(tenantId, id);
        if (task == null) {
            throw new HrBusinessException("交接任务不存在或无权访问");
        }
        HrLifecycleApplication application = lockApplication(tenantId, task.getApplicationId());
        task = taskMapper.selectScopedById(tenantId, id);
        if (task == null || "COMPLETED".equals(task.getStatus())) {
            return;
        }
        if ("RESIGNATION".equalsIgnoreCase(application.getType())
                && !Set.of("APPROVED", "ACCEPTED").contains(application.getStatus())) {
            throw new HrBusinessException("离职申请通过审批后才能确认交接任务");
        }
        task.setStatus("COMPLETED");
        task.setCompletedTime(LocalDateTime.now());
        if (payload != null && payload.getRemark() != null) {
            task.setRemark(payload.getRemark());
        }
        task.setUpdateTime(LocalDateTime.now());
        if (taskMapper.updateById(task) != 1) {
            throw new HrBusinessException("CONFLICT", "交接任务状态已被并发修改，请刷新后重试");
        }
    }

    private void handleSubmit(long tenantId, HrLifecycleApplication application, String currentStatus) {
        if (!Set.of("DRAFT", "REJECTED").contains(currentStatus)) {
            throw new HrBusinessException("INVALID_STATUS", "仅草稿或已驳回状态的申请可以提交审批");
        }
        Map<String, Object> detail = new LinkedHashMap<>(readLifecycleDetail(tenantId, application.getId()));
        if ("RESIGNATION".equalsIgnoreCase(application.getType())) {
            validateSuccessor(tenantId, application, detail);
            saveLifecycleDetail(tenantId, application.getId(), "RESIGNATION", detail);
        }

        String processKey = resolveProcessKey(application.getType());
        String processTitle = buildProcessTitle(application);
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("applicationId", application.getId());
        variables.put("applicationNo", application.getApplicationNo());
        variables.put("type", application.getType());
        variables.put("employeeId", application.getEmployeeId());
        variables.put("candidateId", application.getCandidateId());
        variables.put("employeeName", application.getName());
        variables.put("deptId", application.getDeptId());
        variables.put("postId", application.getPostId());
        variables.put("positionId", application.getPositionId());
        variables.put("effectiveDate", application.getEffectiveDate() == null ? null : application.getEffectiveDate().toString());
        variables.put("remark", application.getRemark());
        if (detail.get("successorUserId") != null) {
            variables.put("successorUserId", detail.get("successorUserId"));
        }

        String reservationToken = workflowBridgeService.submitApproval(
                "HR_LIFECYCLE",
                application.getId(),
                application.getApplicationNo(),
                processKey,
                processTitle,
                null,
                variables);
        application.setStatus("APPROVING");
        application.setProcessInstanceId(reservationToken);
        application.setUpdateBy(guardService.currentUserName());
        application.setUpdateTime(LocalDateTime.now());
        if (applicationMapper.updateById(application) != 1) {
            throw new HrBusinessException("CONFLICT", "申请已被并发修改，请刷新后重试");
        }
        guardService.writeAuditLog("hr_lifecycle_application", application.getId(), "SUBMIT", null, application);
    }

    private void handleCancel(long tenantId,
                              HrLifecycleApplication application,
                              String currentStatus,
                              HrLifecycleStatusChangePayload payload) {
        if (!Set.of("DRAFT", "APPROVING", "APPROVED", "REJECTED").contains(currentStatus)) {
            throw new HrBusinessException("INVALID_STATUS", "当前状态不允许撤销");
        }
        String instanceId = application.getProcessInstanceId();
        application.setStatus("CANCELLED");
        if (payload != null && StringUtils.hasText(payload.getRemark())) {
            application.setRemark(payload.getRemark());
        }
        application.setUpdateBy(guardService.currentUserName());
        application.setUpdateTime(LocalDateTime.now());
        if (applicationMapper.updateById(application) != 1) {
            throw new HrBusinessException("CONFLICT", "申请已被并发修改，请刷新后重试");
        }
        if (StringUtils.hasText(instanceId)) {
            String reason = payload != null && StringUtils.hasText(payload.getRemark())
                    ? payload.getRemark() : "申请人撤回生命周期申请";
            workflowBridgeService.cancelApproval("HR_LIFECYCLE", application.getId(), instanceId, reason);
        }
        guardService.writeAuditLog("hr_lifecycle_application", application.getId(), "CANCEL", null, application);
    }

    private void handleCompleteOrEffective(long tenantId,
                                           HrLifecycleApplication application,
                                           String currentStatus,
                                           HrLifecycleStatusChangePayload payload) {
        if (FINAL_STATUSES.contains(currentStatus)) {
            return;
        }
        if (!Set.of("APPROVED", "ACCEPTED").contains(currentStatus)) {
            throw new HrBusinessException("INVALID_STATUS", "审批通过后才能执行生效或完结操作");
        }
        if ("RESIGNATION".equalsIgnoreCase(application.getType())) {
            if (payload == null || payload.getVersion() == null) {
                throw new HrBusinessException("完成离职须提供当前申请版本，请刷新并核对接任人后重试");
            }
            if (!Objects.equals(payload.getVersion(), application.getVersion())) {
                throw new HrBusinessException("申请已被修改，请刷新并核对接任人后重试");
            }
            Map<String, Object> detail = new LinkedHashMap<>(readLifecycleDetail(tenantId, application.getId()));
            validateSuccessor(tenantId, application, detail);
            saveLifecycleDetail(tenantId, application.getId(), "RESIGNATION", detail);
            List<HrLifecycleTask> tasks = taskMapper.selectByApplicationId(tenantId, application.getId());
            for (HrLifecycleTask task : tasks) {
                if (!"COMPLETED".equals(task.getStatus())) {
                    throw new HrBusinessException("请先完成全部离职交接任务");
                }
            }
        } else if (payload != null && payload.getVersion() != null
                && !Objects.equals(payload.getVersion(), application.getVersion())) {
            throw new HrBusinessException("申请已被修改，请刷新后重试");
        }

        LocalDate actualDate = payload == null ? null
                : (payload.getConfirmDate() != null ? payload.getConfirmDate() : payload.getActualDate());
        if (actualDate != null) {
            Map<String, Object> detail = new LinkedHashMap<>(readLifecycleDetail(tenantId, application.getId()));
            detail.put("actualDate", actualDate.toString());
            if (StringUtils.hasText(payload.getRemark())) {
                detail.put("remark", payload.getRemark());
            }
            saveLifecycleDetail(tenantId, application.getId(), application.getType(), detail);
            application.setEffectiveDate(actualDate);
        }

        String type = application.getType() == null ? "" : application.getType().toUpperCase(Locale.ROOT);
        if ("ONBOARDING".equals(type)) {
            if (application.getEmployeeId() == null) {
                HrEmployeeOnboardingService onboardingService = onboardingServiceProvider.getObject();
                Long employeeId = onboardingService.createEmployeeFromApprovedApplication(application.getId());
                application.setEmployeeId(employeeId);
            }
            application.setStatus("COMPLETED");
        } else if ("RESIGNATION".equals(type)) {
            application.setStatus("COMPLETED");
            applyResignationEffective(tenantId, application);
        } else if ("REGULAR".equals(type) || "REGULARIZATION".equals(type)) {
            application.setStatus("EFFECTIVE");
            applyRegularizationEffective(tenantId, application);
        } else if ("TRANSFER".equals(type)) {
            application.setStatus("EFFECTIVE");
            applyTransferEffective(tenantId, application);
        } else {
            application.setStatus("EFFECTIVE");
        }

        application.setUpdateBy(guardService.currentUserName());
        application.setUpdateTime(LocalDateTime.now());
        if (applicationMapper.updateById(application) != 1) {
            throw new HrBusinessException("CONFLICT", "申请已被并发修改，请刷新后重试");
        }
        guardService.writeAuditLog("hr_lifecycle_application", application.getId(), "EFFECTIVE", null, application);
    }

    private void applyRegularizationEffective(long tenantId, HrLifecycleApplication application) {
        if (application.getEmployeeId() == null) {
            return;
        }
        HrEmployee employee = applicationMapper.lockEmployee(tenantId, application.getEmployeeId());
        if (employee == null) {
            throw new HrBusinessException("EMPLOYEE_NOT_FOUND", "员工档案不存在");
        }
        employee.setEmployeeStatus("ACTIVE");
        employee.setRegularDate(application.getEffectiveDate() != null ? application.getEffectiveDate() : LocalDate.now());
        employee.setUpdateBy(guardService.currentUserName());
        employee.setUpdateTime(LocalDateTime.now());
        employeeMapper.updateById(employee);
    }

    private void applyTransferEffective(long tenantId, HrLifecycleApplication application) {
        if (application.getEmployeeId() == null) {
            return;
        }
        HrEmployee employee = applicationMapper.lockEmployee(tenantId, application.getEmployeeId());
        if (employee == null) {
            throw new HrBusinessException("EMPLOYEE_NOT_FOUND", "员工档案不存在");
        }
        Long oldDeptId = employee.getDeptId();
        Long oldPositionId = employee.getPositionId();
        Long newDeptId = application.getDeptId() != null ? application.getDeptId() : oldDeptId;
        Long newPositionId = application.getPositionId() != null ? application.getPositionId() : oldPositionId;
        if (application.getDeptId() != null) {
            employee.setDeptId(application.getDeptId());
        }
        if (application.getPostId() != null) {
            employee.setPostId(application.getPostId());
        }
        if (application.getPositionId() != null) {
            employee.setPositionId(application.getPositionId());
        }
        employee.setUpdateBy(guardService.currentUserName());
        employee.setUpdateTime(LocalDateTime.now());
        employeeMapper.updateById(employee);

        if (!Objects.equals(oldDeptId, newDeptId) || !Objects.equals(oldPositionId, newPositionId)) {
            organizationService.adjustHeadcountOnEmployeeChange(tenantId, oldDeptId, oldPositionId, -1);
            organizationService.adjustHeadcountOnEmployeeChange(tenantId, newDeptId, newPositionId, 1);
            guardService.invalidateHolidayAssignments();
        }
        syncAuthUserAfterTransfer(employee);
    }

    private void syncAuthUserAfterTransfer(HrEmployee employee) {
        if (employee == null || employee.getUserId() == null) {
            return;
        }
        UserUpdateDTO syncDto = new UserUpdateDTO();
        syncDto.setDeptId(employee.getDeptId());
        syncDto.setForceDeptSync(Boolean.TRUE);
        syncDto.setNickName(employee.getName());
        syncDto.setEmail(employee.getEmail());
        syncDto.setPhonenumber(employee.getPhone());
        if (employee.getPostId() != null) {
            syncDto.setPostIds(List.of(employee.getPostId()));
        }
        R<Void> syncResult = authServiceClient.syncUserProfile(employee.getUserId(), syncDto);
        if (syncResult == null || !syncResult.isSuccess()) {
            throw new HrBusinessException("调岗生效同步系统账号部门失败，请核对后重试");
        }
    }

    private void applyResignationEffective(long tenantId, HrLifecycleApplication application) {
        Long employeeId = application.getEmployeeId();
        if (employeeId == null) {
            return;
        }
        HrEmployee locked = applicationMapper.lockEmployee(tenantId, employeeId);
        if (locked == null) {
            throw new HrBusinessException("离职员工档案不存在，请核对当前申请后重试");
        }
        LocalDate resignDate = application.getEffectiveDate();
        if (resignDate == null) {
            throw new HrBusinessException("离职员工档案或生效日期不完整，请核对当前申请后重试");
        }
        Long deptId = locked.getDeptId() != null ? locked.getDeptId() : application.getDeptId();
        Long positionId = locked.getPositionId() != null ? locked.getPositionId() : application.getPositionId();
        String deptName = deptId == null ? null : orgDirectoryService.findDeptName(tenantId, deptId);
        Map<String, Object> detail = readLifecycleDetail(tenantId, application.getId());
        Long successorUserId = resolveSuccessorUserId(detail);

        locked.setEmployeeStatus("RESIGNED");
        locked.setResignDate(resignDate);
        locked.setUpdateBy(guardService.currentUserName());
        locked.setUpdateTime(LocalDateTime.now());
        employeeMapper.updateById(locked);

        organizationService.adjustHeadcountOnEmployeeChange(tenantId, deptId, positionId, -1);
        guardService.invalidateHolidayAssignments();
        disableAuthUserIfPresent(locked.getUserId());

        String employeeName = StringUtils.hasText(locked.getName()) ? locked.getName() : application.getName();
        hrEventPublisher.publishEmployeeLeft(employeeId, locked.getUserId(), employeeName, deptId, deptName, successorUserId);
    }

    private void disableAuthUserIfPresent(Long userId) {
        if (userId == null) {
            return;
        }
        R<Void> result = authServiceClient.disableUser(userId);
        if (result == null || !result.isSuccess()) {
            throw new HrBusinessException("账号停用结果尚未确认，离职尚未完成；请核对账号状态后重试当前申请");
        }
    }

    private List<HrLifecycleApplicationVO> enrichBatch(long tenantId, List<HrLifecycleApplication> apps) {
        if (apps == null || apps.isEmpty()) {
            return List.of();
        }
        List<Long> appIds = new ArrayList<>(apps.size());
        Set<Long> deptIds = new LinkedHashSet<>();
        Set<Long> postIds = new LinkedHashSet<>();
        Set<Long> positionIds = new LinkedHashSet<>();
        Set<Long> employeeIds = new LinkedHashSet<>();
        for (HrLifecycleApplication app : apps) {
            appIds.add(app.getId());
            if (app.getDeptId() != null) {
                deptIds.add(app.getDeptId());
            }
            if (app.getPostId() != null) {
                postIds.add(app.getPostId());
            }
            if (app.getPositionId() != null) {
                positionIds.add(app.getPositionId());
            }
            if (app.getEmployeeId() != null) {
                employeeIds.add(app.getEmployeeId());
            }
        }

        Map<Long, HrLifecycleDetail> detailByAppId = new LinkedHashMap<>();
        List<HrLifecycleDetail> details = detailMapper.selectByApplicationIds(tenantId, appIds);
        for (HrLifecycleDetail detail : details) {
            detailByAppId.putIfAbsent(detail.getApplicationId(), detail);
        }

        Map<Long, String> deptNames = deptIds.isEmpty() ? Map.of() : orgDirectoryService.findDeptNames(tenantId, deptIds);
        Map<Long, String> postNames = postIds.isEmpty() ? Map.of() : orgDirectoryService.findPostNames(tenantId, postIds);

        Map<Long, HrPosition> positions = new LinkedHashMap<>();
        if (!positionIds.isEmpty()) {
            for (HrPosition pos : positionMapper.selectBatchIds(positionIds)) {
                if (Objects.equals(pos.getTenantId(), tenantId)) {
                    positions.put(pos.getId(), pos);
                }
            }
        }

        Map<Long, HrEmployee> employees = new LinkedHashMap<>();
        if (!employeeIds.isEmpty()) {
            for (HrEmployee emp : employeeMapper.selectBatchIds(employeeIds)) {
                if (Objects.equals(emp.getTenantId(), tenantId)) {
                    employees.put(emp.getId(), emp);
                }
            }
        }

        List<HrLifecycleApplicationVO> result = new ArrayList<>(apps.size());
        for (HrLifecycleApplication app : apps) {
            HrLifecycleApplicationVO vo = new HrLifecycleApplicationVO();
            vo.setId(app.getId());
            vo.setApplicationNo(app.getApplicationNo());
            vo.setType(app.getType());
            vo.setEmployeeId(app.getEmployeeId());
            vo.setCandidateId(app.getCandidateId());
            vo.setName(app.getName());
            vo.setDeptId(app.getDeptId());
            vo.setPostId(app.getPostId());
            vo.setPositionId(app.getPositionId());
            vo.setEffectiveDate(app.getEffectiveDate());
            vo.setExpectedDate(app.getEffectiveDate());
            vo.setOnboardDate(app.getEffectiveDate());
            vo.setStatus(app.getStatus());
            vo.setStatusDesc(statusLabel(app.getStatus()));
            vo.setVersion(app.getVersion());
            vo.setProcessInstanceId(app.getProcessInstanceId());
            vo.setRemark(app.getRemark());
            vo.setCreateBy(app.getCreateBy());
            vo.setUpdateBy(app.getUpdateBy());
            vo.setCreateTime(app.getCreateTime());
            vo.setUpdateTime(app.getUpdateTime());

            if (app.getDeptId() != null) {
                vo.setDeptName(deptNames.get(app.getDeptId()));
            }
            if (app.getPostId() != null) {
                vo.setPostName(postNames.get(app.getPostId()));
            }
            HrPosition pos = app.getPositionId() == null ? null : positions.get(app.getPositionId());
            if (pos != null) {
                vo.setPositionName(pos.getPositionName());
            }
            HrEmployee emp = app.getEmployeeId() == null ? null : employees.get(app.getEmployeeId());
            if (emp != null) {
                vo.setEmployeeName(emp.getName());
                if (!StringUtils.hasText(vo.getName())) {
                    vo.setName(emp.getName());
                }
            } else {
                vo.setEmployeeName(vo.getName());
            }

            HrLifecycleDetail detail = detailByAppId.get(app.getId());
            if (detail != null && detail.getDetailJson() != null) {
                vo.setDetailJson(detail.getDetailJson());
                JsonNode successorIdNode = detail.getDetailJson().get("successorUserId");
                if (successorIdNode != null && !successorIdNode.isNull()) {
                    vo.setSuccessorUserId(viewSupport.toLong(successorIdNode.asText()));
                }
                JsonNode successorNameNode = detail.getDetailJson().get("successorName");
                if (successorNameNode != null && !successorNameNode.isNull()) {
                    vo.setSuccessorName(successorNameNode.asText());
                }
            }
            result.add(vo);
        }
        return result;
    }

    private void saveLifecycleDetail(long tenantId, Long applicationId, String type, Map<String, Object> payload) {
        if (applicationId == null || payload == null || payload.isEmpty()) {
            return;
        }
        ObjectNode detailNode = objectMapper.valueToTree(payload);
        detailNode.put("applicationId", applicationId);
        List<HrLifecycleDetail> existing = detailMapper.selectByApplicationId(tenantId, applicationId);
        LocalDateTime now = LocalDateTime.now();
        if (existing.isEmpty()) {
            HrLifecycleDetail detail = new HrLifecycleDetail();
            detail.setTenantId(tenantId);
            detail.setApplicationId(applicationId);
            detail.setDetailType(StringUtils.hasText(type) ? type : "GENERAL");
            detail.setDetailJson(detailNode);
            detail.setCreateTime(now);
            detail.setUpdateTime(now);
            detailMapper.insert(detail);
        } else {
            HrLifecycleDetail detail = existing.get(0);
            detail.setDetailType(StringUtils.hasText(type) ? type : detail.getDetailType());
            detail.setDetailJson(detailNode);
            detail.setUpdateTime(now);
            detailMapper.updateById(detail);
        }
    }

    private Map<String, Object> readLifecycleDetail(long tenantId, Long applicationId) {
        if (applicationId == null) {
            return Map.of();
        }
        List<HrLifecycleDetail> rows = detailMapper.selectByApplicationId(tenantId, applicationId);
        if (rows.isEmpty() || rows.get(0).getDetailJson() == null) {
            return Map.of();
        }
        return viewSupport.parseJsonObject(rows.get(0).getDetailJson());
    }

    private void createLifecycleTasks(long tenantId, Long applicationId, String type, LocalDate dueDate) {
        if (applicationId == null || !taskMapper.selectByApplicationId(tenantId, applicationId).isEmpty()) {
            return;
        }
        if ("ONBOARDING".equalsIgnoreCase(type)) {
            insertTask(tenantId, applicationId, "开通系统账号", "IT_ACCOUNT", dueDate);
            insertTask(tenantId, applicationId, "准备入职资料", "DOCUMENT", dueDate);
        } else if ("RESIGNATION".equalsIgnoreCase(type)) {
            insertTask(tenantId, applicationId, "资产交接", "HANDOVER", dueDate);
        }
    }

    private void insertTask(long tenantId, Long applicationId, String taskName, String taskType, LocalDate dueDate) {
        HrLifecycleTask task = new HrLifecycleTask();
        task.setTenantId(tenantId);
        task.setApplicationId(applicationId);
        task.setTaskName(taskName);
        task.setTaskType(taskType);
        task.setDueDate(dueDate);
        task.setStatus("PENDING");
        task.setVersion(0);
        LocalDateTime now = LocalDateTime.now();
        task.setCreateTime(now);
        task.setUpdateTime(now);
        taskMapper.insert(task);
    }

    private void validateSuccessor(long tenantId, HrLifecycleApplication application, Map<String, Object> detail) {
        Long successorUserId = resolveSuccessorUserId(detail);
        detail.remove("successorName");
        if (!"RESIGNATION".equalsIgnoreCase(application.getType())) {
            if (successorUserId != null) {
                throw new HrBusinessException("只有离职申请可以指定客户业务接任人");
            }
            return;
        }
        HrEmployee employee = application.getEmployeeId() == null ? null
                : employeeMapper.selectById(application.getEmployeeId());
        if (employee == null || !Objects.equals(employee.getTenantId(), tenantId) || Integer.valueOf(1).equals(employee.getDeleted())) {
            throw new HrBusinessException("离职员工不存在或无权访问");
        }
        application.setDeptId(employee.getDeptId());
        application.setName(employee.getName());
        if (successorUserId == null) {
            return;
        }
        if (employee.getUserId() == null) {
            throw new HrBusinessException("离职员工尚未关联账号，无法指定客户业务接任人");
        }
        if (Objects.equals(successorUserId, employee.getUserId())) {
            throw new HrBusinessException("接任人不能与离职员工为同一人");
        }
        List<HrEmployeeSummaryVO> candidates = employeeDirectory.listEmployeesByUserIds(List.of(successorUserId));
        if (candidates == null || candidates.size() != 1) {
            throw new HrBusinessException("接任人须为本租户有效在职员工");
        }
        HrEmployeeSummaryVO successor = candidates.get(0);
        if (successor == null || !Objects.equals(successor.getTenantId(), tenantId)
                || !Objects.equals(successor.getUserId(), successorUserId)
                || successor.getEmployeeId() == null || successor.getEmployeeId() <= 0
                || successor.getDeptId() == null || successor.getDeptId() <= 0
                || !StringUtils.hasText(successor.getEmployeeName())
                || !successor.isActive() || !successor.isUserEnabled() || !successor.isDepartmentEnabled()) {
            throw new HrBusinessException("接任人须为本租户在职员工，且账号和部门均启用");
        }
        detail.put("successorUserId", successorUserId);
        detail.put("successorName", successor.getEmployeeName());
    }

    private Long resolveSuccessorUserId(Map<String, Object> detail) {
        Object value = detail.get("successorUserId");
        if (value == null || "".equals(String.valueOf(value))) {
            return null;
        }
        Long userId = viewSupport.toLong(value);
        if (userId == null || userId <= 0) {
            throw new HrBusinessException("接任人须为有效用户编号");
        }
        return userId;
    }

    private Map<String, Object> extractDetailPayload(HrLifecycleApplicationPayload payload, Map<String, Object> raw) {
        JsonNode nested = payload.getDetailJson();
        if (nested != null && !nested.isNull() && !nested.isObject()) {
            throw new HrBusinessException("申请明细须为对象");
        }
        Map<String, Object> detail = new LinkedHashMap<>(viewSupport.parseJsonObject(nested));
        if (payload.getSuccessorUserId() != null && detail.containsKey("successorUserId")
                && !Objects.equals(payload.getSuccessorUserId(), resolveSuccessorUserId(detail))) {
            throw new HrBusinessException("接任人字段不一致，请重新选择");
        }
        if (raw != null) {
            for (Map.Entry<String, Object> entry : raw.entrySet()) {
                if (!"detailJson".equals(entry.getKey()) && entry.getValue() != null) {
                    detail.put(entry.getKey(), entry.getValue());
                }
            }
        }
        if (payload.getSuccessorUserId() != null) {
            detail.put("successorUserId", payload.getSuccessorUserId());
        }
        return detail;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toRawMap(HrLifecycleApplicationPayload payload) {
        Map<String, Object> map = objectMapper.convertValue(payload, Map.class);
        Map<String, Object> clean = new LinkedHashMap<>();
        if (map != null) {
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                if (entry.getValue() != null) {
                    clean.put(entry.getKey(), entry.getValue());
                }
            }
        }
        return clean;
    }

    private String resolveProcessKey(String type) {
        String normalized = normalizeType(type);
        return switch (normalized) {
            case "ONBOARDING" -> runtimeSysConfigService.getString(SysConfigKeys.HR_ONBOARDING_PROCESS_KEY, "onboarding_approval");
            case "REGULAR", "REGULARIZATION" -> runtimeSysConfigService.getString("sys.hr.regularization.processKey", "regularization_approval");
            case "TRANSFER" -> runtimeSysConfigService.getString("sys.hr.transfer.processKey", "transfer_approval");
            case "RESIGNATION" -> runtimeSysConfigService.getString("sys.hr.resignation.processKey", "resignation_approval");
            default -> runtimeSysConfigService.getString("sys.hr.lifecycle.processKey", "hr_lifecycle_approval");
        };
    }

    private String buildProcessTitle(HrLifecycleApplication app) {
        String label = switch (normalizeType(app.getType())) {
            case "ONBOARDING" -> "员工入职审批";
            case "REGULAR", "REGULARIZATION" -> "员工转正审批";
            case "TRANSFER" -> "员工调岗审批";
            case "RESIGNATION" -> "员工离职审批";
            default -> "员工异动审批";
        };
        return label + "-" + (StringUtils.hasText(app.getName()) ? app.getName() : app.getApplicationNo());
    }

    private String normalizeType(String type) {
        return StringUtils.hasText(type) ? type.trim().toUpperCase(Locale.ROOT) : "ONBOARDING";
    }

    private String statusLabel(String status) {
        if (!StringUtils.hasText(status)) {
            return "";
        }
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "DRAFT" -> "草稿";
            case "APPROVING" -> "审批中";
            case "APPROVED" -> "已通过";
            case "REJECTED" -> "已驳回";
            case "EFFECTIVE" -> "已生效";
            case "COMPLETED" -> "已完成";
            case "CANCELLED" -> "已撤销";
            default -> status;
        };
    }

    private HrLifecycleApplication requireApplication(long tenantId, Long id) {
        HrLifecycleApplication app = id == null ? null : applicationMapper.selectScopedById(tenantId, id);
        if (app == null) {
            throw new HrBusinessException("申请不存在或无权访问");
        }
        return app;
    }

    private HrLifecycleApplication lockApplication(long tenantId, Long id) {
        requireApplication(tenantId, id);
        HrLifecycleApplication application = applicationMapper.lockForUpdate(tenantId, id);
        if (application == null) {
            throw new HrBusinessException("申请不存在或无权访问");
        }
        return application;
    }

    private long currentTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            tenantId = UserContext.getTenantId();
        }
        if (tenantId == null || tenantId <= 0) {
            throw new HrBusinessException("离职交接缺少租户上下文");
        }
        return tenantId;
    }
}
