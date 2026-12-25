package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.redis.config.RuntimeSysConfigService;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.cloudflow.common.statemachine.core.StateMachine;
import com.cloudflow.common.statemachine.core.StateMachineRegistry;
import com.cloudflow.hr.client.WorkflowServiceClient;
import com.cloudflow.hr.client.dto.ProcessStartDTO;
import com.cloudflow.hr.domain.dto.benefit.HrBenefitRequestDTO;
import com.cloudflow.hr.domain.dto.benefit.HrBenefitRequestQueryDTO;
import com.cloudflow.hr.domain.entity.HrBenefitRequest;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.vo.benefit.HrBenefitRequestVO;
import com.cloudflow.hr.enums.BenefitRequestEvent;
import com.cloudflow.hr.enums.BenefitRequestStatus;
import com.cloudflow.hr.event.HrBenefitRequestSubmittedEvent;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrBenefitRequestMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrEssSupport;
import com.cloudflow.hr.service.HrWorkflowBridgeService;
import com.cloudflow.hr.service.IHrBenefitRequestService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrBenefitRequestServiceImpl implements IHrBenefitRequestService {

    private final HrBenefitRequestMapper requestMapper;
    private final HrEmployeeMapper employeeMapper;
    private final HrDomainGuardService guardService;
    private final HrEssSupport essSupport;
    private final HrWorkflowBridgeService workflowBridgeService;
    private final WorkflowServiceClient workflowServiceClient;
    private final ObjectMapper objectMapper;
    private final StateMachineRegistry stateMachineRegistry;
    private final OutboxPublisher outboxPublisher;
    private final RuntimeSysConfigService runtimeSysConfigService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRequest(HrBenefitRequestDTO dto) {
        HrBenefitRequest request = objectMapper.convertValue(dto, HrBenefitRequest.class);
        request.setTenantId(guardService.currentTenantId());
        if (request.getEmployeeId() == null) {
            request.setEmployeeId(essSupport.currentEmployeeId());
        }
        request.setStatus("DRAFT");
        request.setDeleted(0);
        request.setVersion(0);
        String userName = guardService.currentUserName();
        LocalDateTime now = LocalDateTime.now();
        request.setCreateBy(userName);
        request.setUpdateBy(userName);
        request.setCreateTime(now);
        request.setUpdateTime(now);
        if (!StringUtils.hasText(request.getRequestNo())) {
            request.setRequestNo("BR-" + System.currentTimeMillis());
        }
        requestMapper.insert(request);
        guardService.writeAuditLog("hr_benefit_request", request.getId(), "CREATE", null, request);
        return request.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新福利申请", highRisk = true)
    public void updateRequest(Long requestId, HrBenefitRequestDTO dto) {
        HrBenefitRequest existing = requireRequest(requestId);
        assertOwnerOrPrivileged(existing);
        if (!"DRAFT".equals(existing.getStatus()) && !"REJECTED".equals(existing.getStatus())) {
            throw new HrBusinessException("BENEFIT_REQUEST_STATUS_INVALID", "仅草稿或已驳回的福利申请允许修改");
        }
        if (dto.getSchemeId() != null) {
            existing.setSchemeId(dto.getSchemeId());
        }
        if (dto.getRequestType() != null) {
            existing.setRequestType(dto.getRequestType());
        }
        if (dto.getAmount() != null) {
            existing.setAmount(dto.getAmount());
        }
        if (dto.getPointAmount() != null) {
            existing.setPointAmount(dto.getPointAmount());
        }
        if (dto.getReason() != null) {
            existing.setReason(dto.getReason());
        }
        if (dto.getAttachments() != null) {
            existing.setAttachments(dto.getAttachments());
        }
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        requestMapper.updateById(existing);
        guardService.writeAuditLog("hr_benefit_request", requestId, "UPDATE", null, existing);
    }

    @Override
    public PageResult<HrBenefitRequestVO> page(HrBenefitRequestQueryDTO query) {
        int pageNum = query != null && query.getPageNum() != null && query.getPageNum() > 0 ? query.getPageNum() : 1;
        int pageSize = query != null && query.getPageSize() != null && query.getPageSize() > 0 ? Math.min(query.getPageSize(), 200) : 20;
        IPage<HrBenefitRequest> page = requestMapper.selectRequestPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                query == null ? null : query.getRequestNo(),
                query == null ? null : query.getEmployeeId(),
                query == null ? null : query.getSchemeId(),
                query == null ? null : query.getRequestType(),
                query == null ? null : query.getStatus());
        List<HrBenefitRequestVO> items = page.getRecords().stream()
                .map(row -> objectMapper.convertValue(row, HrBenefitRequestVO.class))
                .toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public HrBenefitRequestVO get(Long requestId) {
        HrBenefitRequest entity = requireRequest(requestId);
        return objectMapper.convertValue(entity, HrBenefitRequestVO.class);
    }

    @Override
    public PageResult<HrBenefitRequestVO> listMine(HrBenefitRequestQueryDTO query) {
        Long mineEmployeeId = essSupport.currentEmployeeId();
        int pageNum = query != null && query.getPageNum() != null && query.getPageNum() > 0 ? query.getPageNum() : 1;
        int pageSize = query != null && query.getPageSize() != null && query.getPageSize() > 0 ? Math.min(query.getPageSize(), 200) : 20;
        IPage<HrBenefitRequest> page = requestMapper.selectRequestPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                query == null ? null : query.getRequestNo(),
                mineEmployeeId,
                query == null ? null : query.getSchemeId(),
                query == null ? null : query.getRequestType(),
                query == null ? null : query.getStatus());
        List<HrBenefitRequestVO> items = page.getRecords().stream()
                .map(row -> objectMapper.convertValue(row, HrBenefitRequestVO.class))
                .toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String submitWorkflow(Long requestId) {
        HrBenefitRequest request = requireRequest(requestId);
        assertOwnerOrPrivileged(request);

        StateMachine<BenefitRequestStatus, BenefitRequestEvent> stateMachine = stateMachineRegistry.require("BenefitRequest");
        BenefitRequestStatus currentStatus = BenefitRequestStatus.valueOf(request.getStatus());
        BenefitRequestStatus newStatus = stateMachine.fire(currentStatus, BenefitRequestEvent.SUBMIT);

        UpdateWrapper<HrBenefitRequest> uw = new UpdateWrapper<>();
        uw.eq("id", requestId).eq("tenant_id", guardService.currentTenantId())
                .set("status", newStatus.name())
                .set("update_by", guardService.currentUserName())
                .set("update_time", LocalDateTime.now());
        requestMapper.update(null, uw);

        HrBenefitRequestSubmittedEvent event = new HrBenefitRequestSubmittedEvent();
        event.setRequestId(requestId);
        event.setRequestNo(request.getRequestNo());
        event.setSubmittedAt(LocalDateTime.now());
        publishBenefitSubmittedEvent(request, event);
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "取消福利申请", highRisk = true)
    public void cancelRequest(Long requestId, String reason) {
        HrBenefitRequest request = requireRequest(requestId);
        assertOwnerOrPrivileged(request);

        StateMachine<BenefitRequestStatus, BenefitRequestEvent> stateMachine = stateMachineRegistry.require("BenefitRequest");
        BenefitRequestStatus currentStatus = BenefitRequestStatus.valueOf(request.getStatus());
        BenefitRequestStatus newStatus = stateMachine.fire(currentStatus, BenefitRequestEvent.CANCEL);

        if (currentStatus == BenefitRequestStatus.APPROVING) {
            workflowBridgeService.cancelApproval("HR_BENEFIT_REQUEST", request.getId(),
                    request.getProcessInstanceId(), reason);
        }

        UpdateWrapper<HrBenefitRequest> uw = new UpdateWrapper<>();
        uw.eq("id", requestId).eq("tenant_id", guardService.currentTenantId())
                .set("status", newStatus.name())
                .set("update_by", guardService.currentUserName())
                .set("update_time", LocalDateTime.now());
        requestMapper.update(null, uw);
    }

    public void startBenefitWorkflow(HrBenefitRequest request) {
        ProcessStartDTO dto = new ProcessStartDTO();
        dto.setTenantId(request.getTenantId() != null ? request.getTenantId() : guardService.currentTenantId());
        dto.setProcessDefinitionKey(runtimeSysConfigService.getString(
                SysConfigKeys.HR_BENEFIT_REQUEST_PROCESS_KEY,
                "wf_hr_benefit_request"));
        dto.setBusinessType("HR_BENEFIT_REQUEST");
        dto.setBusinessId(request.getId());
        dto.setBusinessNo(request.getRequestNo());
        dto.setProcessTitle("福利申领-" + request.getRequestNo());
        dto.setStartUserId(resolveStartUserId(request.getEmployeeId()));
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("requestId", request.getId());
        vars.put("employeeId", request.getEmployeeId());
        vars.put("amount", request.getAmount());
        vars.put("pointAmount", request.getPointAmount());
        vars.put("requestType", request.getRequestType());
        dto.setVariables(vars);
        R<String> response = workflowServiceClient.startProcess(dto);
        if (response == null || !response.isSuccess() || !StringUtils.hasText(response.getData())) {
            String msg = response == null ? "Workflow service unavailable" : response.getMsg();
            throw new HrBusinessException("WORKFLOW_START_FAILED", "福利申领审批启动失败：" + msg);
        }
        UpdateWrapper<HrBenefitRequest> uw = new UpdateWrapper<>();
        uw.eq("id", request.getId()).eq("tenant_id", dto.getTenantId())
                .and(item -> item.isNull("process_instance_id").or().eq("process_instance_id", ""))
                .set("process_instance_id", response.getData())
                .set("update_time", LocalDateTime.now());
        requestMapper.update(null, uw);
    }

    private HrBenefitRequest requireRequest(Long requestId) {
        HrBenefitRequest row = requestId == null ? null : requestMapper.selectById(requestId);
        if (row == null || Objects.equals(row.getDeleted(), 1)
                || !Objects.equals(row.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("BENEFIT_REQUEST_NOT_FOUND", "福利申领不存在：" + requestId);
        }
        return row;
    }

    private void assertOwnerOrPrivileged(HrBenefitRequest request) {
        if (guardService.isPrivilegedUser() || request.getEmployeeId() == null) {
            return;
        }
        Long ownerUserId = resolveOwnerUserId(request.getEmployeeId());
        if (ownerUserId != null) {
            DataScopeUtils.assertOwnership(ownerUserId, "福利申请");
        }
    }

    private Long resolveStartUserId(Long employeeId) {
        Long ownerUserId = resolveOwnerUserId(employeeId);
        return ownerUserId != null ? ownerUserId : UserContext.getUserId();
    }

    private Long resolveOwnerUserId(Long employeeId) {
        if (employeeId == null) {
            return null;
        }
        HrEmployee employee = employeeMapper.selectById(employeeId);
        return employee != null ? employee.getUserId() : null;
    }

    private void publishBenefitSubmittedEvent(HrBenefitRequest request, HrBenefitRequestSubmittedEvent event) {
        try {
            BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                    .eventType("HR_BENEFIT_REQUEST_SUBMITTED")
                    .sourceModule("cloudflow-hr")
                    .sourceId(request.getId())
                    .tenantId(request.getTenantId())
                    .payload(objectMapper.writeValueAsString(event))
                    .build();
            outboxPublisher.publish(envelope);
        } catch (Exception e) {
            throw new HrBusinessException("WORKFLOW_EVENT_PUBLISH_FAILED", "福利申领流程事件发布失败");
        }
    }
}
