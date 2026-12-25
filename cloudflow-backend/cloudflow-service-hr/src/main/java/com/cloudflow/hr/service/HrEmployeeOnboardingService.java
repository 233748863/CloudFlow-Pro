package com.cloudflow.hr.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.event.workflow.WorkflowFallbackRetryContext;
import com.cloudflow.common.redis.config.RuntimeSysConfigService;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.client.AuthServiceClient;
import com.cloudflow.hr.client.WorkflowServiceClient;
import com.cloudflow.hr.client.dto.ProcessStartDTO;
import com.cloudflow.hr.client.dto.UserCreateDTO;
import com.cloudflow.hr.domain.dto.HrEmployeePayload;
import com.cloudflow.hr.domain.dto.HrLifecycleApplicationPayload;
import com.cloudflow.hr.domain.entity.HrCandidate;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrLifecycleApplication;
import com.cloudflow.hr.domain.entity.HrLifecycleDetail;
import com.cloudflow.hr.domain.entity.HrOffer;
import com.cloudflow.hr.domain.entity.HrPosition;
import com.cloudflow.hr.domain.vo.employee.HrEmployeeOnboardingResultVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrCandidateMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrLifecycleApplicationMapper;
import com.cloudflow.hr.mapper.HrLifecycleDetailMapper;
import com.cloudflow.hr.mapper.HrOfferMapper;
import com.cloudflow.hr.mapper.HrPositionMapper;
import com.cloudflow.hr.mapper.HrRecruitmentRequisitionMapper;
import com.cloudflow.hr.mapper.HrWorkflowBindingMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrEmployeeOnboardingService {

    public static final String SUBMITTED_EVENT = "HR_EMPLOYEE_ONBOARDING_SUBMITTED";

    private static final long DEFAULT_TENANT_ID = 100000L;
    private static final String DEFAULT_PROCESS_KEY = "onboarding_approval";
    private static final String EMPLOYEE_CREATION_SOURCE_FIELD = "employeeCreationSource";
    private static final String EMPLOYEE_CREATION_SOURCE_VALUE = "EMPLOYEE_DIALOG_WORKFLOW";

    private final HrLifecycleService lifecycleService;
    private final HrEmployeeService employeeService;
    private final HrViewSupport viewSupport;
    private final WorkflowServiceClient workflowServiceClient;
    private final AuthServiceClient authServiceClient;
    private final RuntimeSysConfigService runtimeSysConfigService;
    private final HrEmployeeMapper employeeMapper;
    private final HrLifecycleApplicationMapper lifecycleApplicationMapper;
    private final HrLifecycleDetailMapper lifecycleDetailMapper;
    private final HrCandidateMapper candidateMapper;
    private final HrOfferMapper offerMapper;
    private final HrPositionMapper positionMapper;
    private final HrRecruitmentRequisitionMapper requisitionMapper;
    private final HrReferralProgressService referralProgress;
    private final HrWorkflowBindingMapper workflowBindingMapper;
    private final ObjectMapper objectMapper;
    private final PlatformTransactionManager transactionManager;
    private final OutboxPublisher outboxPublisher;

    public HrEmployeeOnboardingResultVO submit(HrEmployeePayload payload) {
        normalizeAndValidate(payload);
        ProcessStartDTO request = Objects.requireNonNull(localTransaction().execute(status -> prepareApplication(payload)));
        String processInstanceId;
        try {
            processInstanceId = startPersistedWorkflow(request);
        } catch (RuntimeException failure) {
            log.warn("入职审批启动或回填未完成，保留已保存申请等待重试，applicationId={}, failureType={}",
                    request.getBusinessId(), failure.getClass().getSimpleName());
            throw new HrBusinessException("WORKFLOW_START_FAILED",
                    "入职申请 [" + request.getBusinessNo() + "] 已保存，审批启动暂未完成，系统已登记重试，请勿重复提交", failure);
        }
        if (!StringUtils.hasText(processInstanceId)) {
            throw new HrBusinessException("ONBOARDING_NOT_PENDING", "入职申请已结束或撤销，无法启动审批");
        }
        return new HrEmployeeOnboardingResultVO(request.getBusinessId(), request.getBusinessNo(), processInstanceId);
    }

    public String startPersistedWorkflow(ProcessStartDTO request) {
        TransactionTemplate withoutTransaction = new TransactionTemplate(transactionManager);
        withoutTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_NOT_SUPPORTED);
        return withoutTransaction.execute(status -> performWorkflowStart(request));
    }

    private ProcessStartDTO prepareApplication(HrEmployeePayload payload) {
        assertEmployeeNoAvailable(payload.getEmployeeNo(), null);

        HrLifecycleApplicationPayload application = new HrLifecycleApplicationPayload();
        application.setApplicationNo(lifecycleService.nextApplicationNo());
        application.setType("ONBOARDING");
        application.setName(payload.getName());
        application.setDeptId(payload.getDeptId());
        application.setPostId(payload.getPostId());
        application.setPositionId(payload.getPositionId());
        application.setEffectiveDate(payload.getHireDate());
        application.setStatus("APPROVING");

        @SuppressWarnings("unchecked")
        Map<String, Object> employeeDetail = new LinkedHashMap<>(objectMapper.convertValue(payload, Map.class));
        employeeDetail.values().removeIf(Objects::isNull);
        employeeDetail.put(EMPLOYEE_CREATION_SOURCE_FIELD, EMPLOYEE_CREATION_SOURCE_VALUE);
        viewSupport.putDeptName(employeeDetail);
        viewSupport.putPostName(employeeDetail);
        viewSupport.putPositionSnapshot(employeeDetail);
        Long applicationId = lifecycleService.createApplication(application, employeeDetail);
        ProcessStartDTO request = createWorkflowRequest(applicationId, application, payload, employeeDetail);
        validateWorkflowRequest(request);
        try {
            outboxPublisher.publish(BusinessEventEnvelope.builder()
                    .eventType(SUBMITTED_EVENT)
                    .sourceModule("cloudflow-hr")
                    .sourceId(applicationId)
                    .tenantId(request.getTenantId())
                    .payload(objectMapper.writeValueAsString(request))
                    .build());
        } catch (JsonProcessingException failure) {
            throw new HrBusinessException("WORKFLOW_EVENT_PUBLISH_FAILED", "入职审批启动记录保存失败", failure);
        }
        return request;
    }

    /**
     * 唯一入职落地管道：审批通过后幂等开通 sys_user、写入 hr_employee、扣减 hr_headcount，并回写招聘候选人/需求状态。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createEmployeeFromApprovedApplication(Long applicationId) {
        long tenantId = currentTenantId();
        HrLifecycleApplication application = lifecycleApplicationMapper.lockForUpdate(tenantId, applicationId);
        if (application == null || !"ONBOARDING".equalsIgnoreCase(application.getType())) {
            throw new HrBusinessException("ONBOARDING_NOT_FOUND", "入职申请不存在：" + applicationId);
        }
        if (application.getEmployeeId() != null) {
            return application.getEmployeeId();
        }

        HrEmployeePayload payload = buildEmployeePayload(tenantId, application);
        normalizeAndValidate(payload);
        assertEmployeeNoAvailable(payload.getEmployeeNo(), applicationId);

        if (payload.getUserId() == null) {
            Long provisionedUserId = provisionAuthUser(tenantId, payload);
            payload.setUserId(provisionedUserId);
        }

        try {
            Long employeeId = employeeService.createEmployeeInternal(payload, true);
            application.setEmployeeId(employeeId);
            application.setUpdateTime(LocalDateTime.now());
            lifecycleApplicationMapper.updateById(application);

            syncRecruitmentAfterOnboarding(tenantId, application, employeeId);
            return employeeId;
        } catch (DuplicateKeyException ex) {
            throw HrBusinessException.duplicateEmployeeNo(payload.getEmployeeNo());
        }
    }

    public boolean isEmployeeCreationRequest(Long applicationId) {
        HrLifecycleDetail detail = findOnboardingDetail(applicationId);
        return detail != null
                && detail.getDetailJson() != null
                && EMPLOYEE_CREATION_SOURCE_VALUE.equals(
                        detail.getDetailJson().path(EMPLOYEE_CREATION_SOURCE_FIELD).asText());
    }

    private Long provisionAuthUser(long tenantId, HrEmployeePayload payload) {
        UserCreateDTO dto = new UserCreateDTO();
        dto.setTenantId(tenantId);
        dto.setDeptId(payload.getDeptId());
        String baseUserName = payload.getEmployeeNo().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_.-]", "");
        dto.setUserName(StringUtils.hasText(baseUserName) ? baseUserName : "emp" + System.currentTimeMillis());
        dto.setNickName(payload.getName());
        dto.setEmail(payload.getEmail());
        dto.setPhonenumber(payload.getPhone());
        dto.setSex(toUserSex(payload.getGender()));
        dto.setStatus("0");
        dto.setRemark("HR入职管道自动开通");
        Long postId = payload.getPostId();
        if (postId == null && payload.getPositionId() != null) {
            HrPosition pos = positionMapper.selectById(payload.getPositionId());
            if (pos != null) {
                postId = pos.getPostId();
            }
        }
        if (postId != null) {
            dto.setPostIds(List.of(postId));
        }
        R<Long> result = authServiceClient.provisionUserFromHr(dto);
        if (result == null || !result.isSuccess() || result.getData() == null) {
            String message = result == null ? "认证服务无响应" : result.getMsg();
            throw new HrBusinessException("AUTH_USER_PROVISION_FAILED", "入职自动开通登录账号失败：" + message);
        }
        return result.getData();
    }

    private void syncRecruitmentAfterOnboarding(long tenantId, HrLifecycleApplication application, Long employeeId) {
        if (application.getCandidateId() == null) {
            return;
        }
        HrCandidate candidate = candidateMapper.selectById(application.getCandidateId());
        if (candidate == null || !Objects.equals(candidate.getTenantId(), tenantId)) {
            return;
        }
        HrEmployee employee = employeeMapper.selectById(employeeId);
        HrLifecycleDetail detail = findOnboardingDetail(application.getId());
        Long offerId = detail != null && detail.getDetailJson() != null && detail.getDetailJson().hasNonNull("offerId")
                ? detail.getDetailJson().get("offerId").asLong() : null;
        HrOffer offer = offerId != null ? offerMapper.selectById(offerId) : null;
        if (offer != null && employee != null && referralProgress.offerEmployment(offer, employee)) {
            return;
        }
        boolean wasHired = "HIRED".equalsIgnoreCase(candidate.getStatus());
        candidate.setStatus("HIRED");
        candidate.setUpdateTime(LocalDateTime.now());
        candidateMapper.updateById(candidate);
        if (!wasHired && candidate.getRequisitionId() != null) {
            requisitionMapper.incrementHiredCount(tenantId, candidate.getRequisitionId(), "ONBOARDING", LocalDateTime.now());
        }
    }

    private HrEmployeePayload buildEmployeePayload(long tenantId, HrLifecycleApplication application) {
        HrLifecycleDetail detail = findOnboardingDetail(application.getId());
        HrEmployeePayload payload;
        if (detail != null && detail.getDetailJson() != null) {
            ObjectNode employeeJson = detail.getDetailJson().deepCopy();
            employeeJson.remove(EMPLOYEE_CREATION_SOURCE_FIELD);
            employeeJson.remove("applicationId");
            employeeJson.remove("offerId");
            employeeJson.remove("salary");
            payload = objectMapper.convertValue(employeeJson, HrEmployeePayload.class);
        } else {
            payload = new HrEmployeePayload();
        }
        if (!StringUtils.hasText(payload.getName())) {
            payload.setName(application.getName());
        }
        if (payload.getDeptId() == null) {
            payload.setDeptId(application.getDeptId());
        }
        if (payload.getPostId() == null) {
            payload.setPostId(application.getPostId());
        }
        if (payload.getPositionId() == null) {
            payload.setPositionId(application.getPositionId());
        }
        if (payload.getHireDate() == null) {
            payload.setHireDate(application.getEffectiveDate() != null ? application.getEffectiveDate() : LocalDate.now());
        }
        if (!StringUtils.hasText(payload.getEmployeeNo())) {
            payload.setEmployeeNo(viewSupport.nextNo("EMP"));
        }
        if (!StringUtils.hasText(payload.getEmployeeType())) {
            payload.setEmployeeType("FULL_TIME");
        }
        if (!StringUtils.hasText(payload.getEmployeeStatus())) {
            payload.setEmployeeStatus("PROBATION");
        }
        if (application.getCandidateId() != null && (!StringUtils.hasText(payload.getPhone()) || !StringUtils.hasText(payload.getEmail()))) {
            HrCandidate candidate = candidateMapper.selectById(application.getCandidateId());
            if (candidate != null && Objects.equals(candidate.getTenantId(), tenantId)) {
                if (!StringUtils.hasText(payload.getPhone())) {
                    payload.setPhone(candidate.getPhone());
                }
                if (!StringUtils.hasText(payload.getEmail())) {
                    payload.setEmail(candidate.getEmail());
                }
                if (!StringUtils.hasText(payload.getGender())) {
                    payload.setGender(candidate.getGender());
                }
            }
        }
        return payload;
    }

    private ProcessStartDTO createWorkflowRequest(Long applicationId,
                                                  HrLifecycleApplicationPayload application,
                                                  HrEmployeePayload employee,
                                                  Map<String, Object> employeeDetail) {
        ProcessStartDTO dto = new ProcessStartDTO();
        dto.setTenantId(currentTenantId());
        dto.setProcessDefinitionKey(runtimeSysConfigService.getString(
                SysConfigKeys.HR_ONBOARDING_PROCESS_KEY, DEFAULT_PROCESS_KEY));
        dto.setBusinessType("HR_LIFECYCLE");
        dto.setBusinessId(applicationId);
        dto.setBusinessNo(application.getApplicationNo());
        dto.setProcessTitle("员工入职审批-" + employee.getName());
        dto.setStartUserId(UserContext.getUserId());

        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("applicationId", applicationId);
        variables.put("employeeNo", employee.getEmployeeNo());
        variables.put("employeeName", employee.getName());
        variables.put("deptId", employee.getDeptId());
        variables.put("deptName", employeeDetail.get("deptName"));
        variables.put("postId", employee.getPostId());
        variables.put("postName", employeeDetail.get("postName"));
        variables.put("positionId", employee.getPositionId());
        variables.put("positionName", employeeDetail.get("positionName"));
        variables.put("employeeType", employee.getEmployeeType());
        variables.put("employeeStatus", employee.getEmployeeStatus());
        variables.put("onboardDate", employee.getHireDate());
        variables.put("remark", application.getRemark());
        dto.setVariables(variables);
        return dto;
    }

    private String performWorkflowStart(ProcessStartDTO request) {
        validateWorkflowRequest(request);
        HrLifecycleApplication application = loadWorkflowApplication(request);
        if (application == null) {
            return null;
        }
        if (StringUtils.hasText(application.getProcessInstanceId())) {
            return application.getProcessInstanceId();
        }
        if (!"APPROVING".equals(application.getStatus())) {
            return null;
        }
        AtomicReference<R<String>> result = new AtomicReference<>();
        WorkflowFallbackRetryContext.runRetrying(() -> result.set(workflowServiceClient.startProcess(request)));
        R<String> response = result.get();
        if (response == null || !response.isSuccess() || !StringUtils.hasText(response.getData())) {
            String message = response == null ? "Workflow 服务无响应" : response.getMsg();
            throw new HrBusinessException("WORKFLOW_START_FAILED", "员工入职审批启动失败：" + message);
        }
        String processInstanceId = response.getData();
        localTransaction().executeWithoutResult(status -> {
            HrLifecycleApplication current = loadWorkflowApplication(request);
            if (current == null) {
                throw new HrBusinessException("ONBOARDING_NOT_FOUND", "入职申请不存在：" + request.getBusinessId());
            }
            if (StringUtils.hasText(current.getProcessInstanceId())) {
                if (!processInstanceId.equals(current.getProcessInstanceId())) {
                    throw new HrBusinessException("ONBOARDING_PROCESS_CONFLICT", "入职申请已关联其他审批流程");
                }
                return;
            }
            workflowBindingMapper.bindLifecycleInstance(request.getTenantId(), request.getBusinessId(), null, processInstanceId, LocalDateTime.now());
        });
        return processInstanceId;
    }

    private HrLifecycleApplication loadWorkflowApplication(ProcessStartDTO request) {
        HrLifecycleApplication application = lifecycleApplicationMapper.selectById(request.getBusinessId());
        if (application == null || Integer.valueOf(1).equals(application.getDeleted())) {
            return null;
        }
        if (!Objects.equals(request.getTenantId(), application.getTenantId())
                || !"ONBOARDING".equals(application.getType())
                || !Objects.equals(request.getBusinessNo(), application.getApplicationNo())
                || !isEmployeeCreationRequest(request.getBusinessId())) {
            throw new HrBusinessException("ONBOARDING_REQUEST_MISMATCH", "入职申请与审批启动记录不匹配");
        }
        return application;
    }

    private void validateWorkflowRequest(ProcessStartDTO request) {
        Long tenantId = TenantContext.getTenantId() != null ? TenantContext.getTenantId() : UserContext.getTenantId();
        if (request == null || request.getBusinessId() == null || request.getStartUserId() == null
                || !"HR_LIFECYCLE".equals(request.getBusinessType())
                || !StringUtils.hasText(request.getBusinessNo())
                || !StringUtils.hasText(request.getProcessDefinitionKey())
                || tenantId == null || !tenantId.equals(request.getTenantId())
                || (UserContext.getTenantId() != null && !tenantId.equals(UserContext.getTenantId()))) {
            throw new HrBusinessException("ONBOARDING_REQUEST_INVALID", "入职审批启动参数或租户上下文无效");
        }
    }

    private TransactionTemplate localTransaction() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return transaction;
    }

    private HrLifecycleDetail findOnboardingDetail(Long applicationId) {
        return lifecycleDetailMapper.selectOnboardingDetail(currentTenantId(), applicationId);
    }

    private void assertEmployeeNoAvailable(String employeeNo, Long currentApplicationId) {
        Long tenantId = currentTenantId();
        long employeeCount = employeeMapper.selectCount(new LambdaQueryWrapper<HrEmployee>()
                .eq(HrEmployee::getTenantId, tenantId)
                .eq(HrEmployee::getEmployeeNo, employeeNo)
                .eq(HrEmployee::getDeleted, 0));
        if (employeeCount > 0) {
            throw HrBusinessException.duplicateEmployeeNo(employeeNo);
        }

        List<Long> applicationIds = lifecycleApplicationMapper.selectActiveOnboardingIds(tenantId, currentApplicationId);
        if (applicationIds == null || applicationIds.isEmpty()) {
            return;
        }
        List<HrLifecycleDetail> details = lifecycleDetailMapper.selectOnboardingDetailsByAppIds(tenantId, applicationIds);
        Set<Long> checkedApplications = new HashSet<>();
        for (HrLifecycleDetail detail : details) {
            if (!checkedApplications.add(detail.getApplicationId()) || detail.getDetailJson() == null) {
                continue;
            }
            String pendingEmployeeNo = detail.getDetailJson().path("employeeNo").asText("").trim();
            if (employeeNo.equalsIgnoreCase(pendingEmployeeNo)) {
                throw new HrBusinessException("DUPLICATE_ONBOARDING_EMPLOYEE_NO",
                        "工号 [" + employeeNo + "] 已存在未结束的入职审批");
            }
        }
    }

    private void normalizeAndValidate(HrEmployeePayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "员工资料不能为空");
        }
        payload.setEmployeeNo(trim(payload.getEmployeeNo()));
        payload.setName(trim(payload.getName()));
        payload.setPhone(trimToNull(payload.getPhone()));
        payload.setEmail(trimToNull(payload.getEmail()));
        if (!StringUtils.hasText(payload.getEmployeeNo())) {
            throw new HrBusinessException("INVALID_PARAMETER", "工号不能为空");
        }
        if (!StringUtils.hasText(payload.getName())) {
            throw new HrBusinessException("INVALID_PARAMETER", "姓名不能为空");
        }
        if (!"PENDING".equals(payload.getEmployeeStatus()) && payload.getHireDate() == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "待入职之外的员工状态必须填写入职日期");
        }
        LocalDate hireDate = payload.getHireDate();
        if (hireDate != null && payload.getRegularDate() != null && payload.getRegularDate().isBefore(hireDate)) {
            throw new HrBusinessException("INVALID_PARAMETER", "转正日期不能早于入职日期");
        }
        if (hireDate != null && payload.getResignDate() != null && payload.getResignDate().isBefore(hireDate)) {
            throw new HrBusinessException("INVALID_PARAMETER", "离职日期不能早于入职日期");
        }
    }

    private String toUserSex(String gender) {
        if (!StringUtils.hasText(gender)) {
            return "2";
        }
        String upper = gender.trim().toUpperCase(java.util.Locale.ROOT);
        if ("M".equals(upper) || "MALE".equals(upper) || "男".equals(gender) || "0".equals(upper)) {
            return "0";
        }
        if ("F".equals(upper) || "FEMALE".equals(upper) || "女".equals(gender) || "1".equals(upper)) {
            return "1";
        }
        return "2";
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private String trimToNull(String value) {
        String trimmed = trim(value);
        return StringUtils.hasText(trimmed) ? trimmed : null;
    }

    private Long currentTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            return tenantId;
        }
        tenantId = UserContext.getTenantId();
        return tenantId == null ? DEFAULT_TENANT_ID : tenantId;
    }
}
