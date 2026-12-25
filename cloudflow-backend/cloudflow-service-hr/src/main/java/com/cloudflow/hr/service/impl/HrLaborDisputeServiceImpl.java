package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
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
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.cloudflow.hr.client.WorkflowServiceClient;
import com.cloudflow.hr.client.dto.ProcessStartDTO;
import com.cloudflow.hr.domain.dto.dispute.HrLaborDisputeDTO;
import com.cloudflow.hr.domain.dto.dispute.HrLaborDisputeQueryDTO;
import com.cloudflow.hr.domain.entity.HrDisputeEvidence;
import com.cloudflow.hr.domain.entity.HrLaborDispute;
import com.cloudflow.hr.domain.vo.dispute.HrDisputeEvidenceVO;
import com.cloudflow.hr.domain.vo.dispute.HrLaborDisputeVO;
import com.cloudflow.hr.event.HrLaborDisputeSubmittedEvent;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrDisputeEvidenceMapper;
import com.cloudflow.hr.mapper.HrLaborDisputeMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrEmployeeReadScope;
import com.cloudflow.hr.service.HrGrievanceAccessService;
import com.cloudflow.hr.service.HrHException;
import com.cloudflow.hr.service.HrHSupport;
import com.cloudflow.hr.service.IHrLaborDisputeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrLaborDisputeServiceImpl implements IHrLaborDisputeService {

    private final HrLaborDisputeMapper disputeMapper;
    private final HrDisputeEvidenceMapper evidenceMapper;
    private final HrDomainGuardService guardService;
    private final HrHSupport hrSupport;
    private final WorkflowServiceClient workflowServiceClient;
    private final ObjectMapper objectMapper;
    private final OutboxPublisher outboxPublisher;
    private final RuntimeSysConfigService runtimeSysConfigService;
    private final HrGrievanceAccessService grievanceAccess;

    @Override
    @Audit(name = "登记劳动争议", providedSnapshots = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public Long registerDispute(HrLaborDisputeDTO dto) {
        HrLaborDispute dispute = new HrLaborDispute();
        applyDto(dispute, dto);
        dispute.setTenantId(guardService.currentTenantId());
        if (!StringUtils.hasText(dispute.getDisputeNo())) {
            dispute.setDisputeNo("LD-" + System.currentTimeMillis());
        }
        if (!StringUtils.hasText(dispute.getStatus())) {
            dispute.setStatus("REGISTERED");
        }
        if (dispute.getOpenedAt() == null) {
            dispute.setOpenedAt(LocalDate.now());
        }
        dispute.setDeleted(0);
        dispute.setCreateBy(guardService.currentUserName());
        dispute.setUpdateBy(guardService.currentUserName());
        dispute.setCreateTime(LocalDateTime.now());
        dispute.setUpdateTime(LocalDateTime.now());
        disputeMapper.insert(dispute);
        guardService.writeAuditLog("hr_labor_dispute", dispute.getId(), "CREATE", null, dispute);
        return dispute.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新劳动争议", providedSnapshots = true, highRisk = true)
    public void updateDispute(Long disputeId, HrLaborDisputeDTO dto) {
        grievanceAccess.assertDisputeAccess(disputeId);
        HrLaborDispute existing = requireScopedDispute(disputeId);
        HrLaborDispute snapshot = new HrLaborDispute();
        BeanUtils.copyProperties(existing, snapshot);
        applyDto(existing, dto);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (disputeMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "劳动争议已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_labor_dispute", disputeId, "UPDATE", snapshot, existing);
    }

    @Override
    public PageResult<HrLaborDisputeVO> page(HrLaborDisputeQueryDTO query) {
        int pageNum = (query == null || query.getPageNum() == null || query.getPageNum() < 1) ? 1 : query.getPageNum();
        int pageSize = (query == null || query.getPageSize() == null || query.getPageSize() < 1)
                ? 20 : Math.min(query.getPageSize(), 200);
        HrEmployeeReadScope readScope = guardService.employeeReadScope();
        HrGrievanceAccessService.DisputeReadScope disputeScope = grievanceAccess.disputeReadScope();
        IPage<HrLaborDispute> page = disputeMapper.selectDisputePage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                trimOrNull(query == null ? null : query.getDisputeNo()),
                query == null ? null : query.getApplicantEmployeeId(),
                trimOrNull(query == null ? null : query.getDisputeType()),
                trimOrNull(query == null ? null : query.getStatus()),
                query == null ? null : query.getOpenedFrom(),
                query == null ? null : query.getOpenedTo(),
                trimOrNull(query == null ? null : query.getKeyword()),
                readScope.scopeMode(),
                readScope.userId(),
                readScope.creator(),
                readScope.departmentIds(),
                disputeScope.allowed(),
                disputeScope.excluded());
        List<HrLaborDisputeVO> items = page.getRecords().stream().map(this::toVO).toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public HrLaborDisputeVO get(Long disputeId) {
        grievanceAccess.assertDisputeAccess(disputeId);
        HrLaborDispute dispute = findScopedDispute(disputeId);
        return dispute == null ? null : toVO(dispute);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String submitWorkflow(Long disputeId) {
        grievanceAccess.assertDisputeAccess(disputeId);
        HrLaborDispute dispute = requireScopedDispute(disputeId);
        if (!"REGISTERED".equals(dispute.getStatus()) && !"MEDIATED".equals(dispute.getStatus())) {
            throw new HrBusinessException("LABOR_DISPUTE_STATUS_INVALID",
                    "状态 " + dispute.getStatus() + " 不允许发起审批");
        }
        String nextStatus = "REGISTERED".equals(dispute.getStatus()) ? "MEDIATING" : "ARBITRATING";
        UpdateWrapper<HrLaborDispute> uw = new UpdateWrapper<>();
        uw.eq("id", disputeId).eq("tenant_id", guardService.currentTenantId())
                .set("status", nextStatus)
                .set("update_time", LocalDateTime.now());
        disputeMapper.update(null, uw);
        HrLaborDisputeSubmittedEvent event = new HrLaborDisputeSubmittedEvent();
        event.setDisputeId(disputeId);
        event.setDisputeNo(dispute.getDisputeNo());
        event.setSubmittedAt(LocalDateTime.now());
        publishLaborDisputeSubmittedEvent(dispute, event);
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long disputeId, String reason) {
        grievanceAccess.assertDisputeAccess(disputeId);
        requireScopedDispute(disputeId);
        UpdateWrapper<HrLaborDispute> uw = new UpdateWrapper<>();
        uw.eq("id", disputeId).eq("tenant_id", guardService.currentTenantId())
                .set("status", "CLOSED")
                .set("closed_at", LocalDate.now())
                .set("close_reason", reason)
                .set("update_time", LocalDateTime.now())
                .set("update_by", guardService.currentUserName());
        disputeMapper.update(null, uw);
    }

    @Override
    public PageResult<HrDisputeEvidenceVO> listEvidence(Long disputeId) {
        grievanceAccess.assertDisputeAccess(disputeId);
        requireScopedDispute(disputeId);
        List<HrDisputeEvidence> rows = evidenceMapper.selectByDispute(guardService.currentTenantId(), disputeId);
        List<HrDisputeEvidenceVO> items = rows.stream().map(this::toEvidenceVO).toList();
        return PageResult.of(items, items.size(), 1, Math.max(items.size(), 20));
    }

    public void startLaborDisputeWorkflow(HrLaborDispute dispute) {
        Long startUserId = dispute.getApplicantEmployeeId() != null
                ? hrSupport.linkedUser(hrSupport.employee(dispute.getApplicantEmployeeId()))
                : UserContext.getUserId();
        if (startUserId == null || startUserId <= 0) {
            throw new HrBusinessException("EMPLOYEE_ACCOUNT_NOT_BOUND", "劳动争议申请人未绑定系统账号，无法发起审批");
        }
        ProcessStartDTO dto = new ProcessStartDTO();
        dto.setTenantId(dispute.getTenantId());
        dto.setProcessDefinitionKey(runtimeSysConfigService.getString(
                SysConfigKeys.HR_DISPUTE_PROCESS_KEY,
                "wf_hr_labor_dispute"));
        dto.setBusinessType("HR_LABOR_DISPUTE");
        dto.setBusinessId(dispute.getId());
        dto.setBusinessNo(dispute.getDisputeNo());
        dto.setProcessTitle("劳动争议-" + dispute.getDisputeNo());
        dto.setStartUserId(startUserId);
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("disputeId", dispute.getId());
        vars.put("disputeType", dispute.getDisputeType());
        vars.put("claimAmount", dispute.getClaimAmount());
        dto.setVariables(vars);
        R<String> response = workflowServiceClient.startProcess(dto);
        if (response == null || !response.isSuccess() || !StringUtils.hasText(response.getData())) {
            String msg = response == null ? "Workflow 服务无响应" : response.getMsg();
            throw new HrBusinessException("WORKFLOW_START_FAILED", "劳动争议审批启动失败：" + msg);
        }
        UpdateWrapper<HrLaborDispute> uw = new UpdateWrapper<>();
        uw.eq("id", dispute.getId()).eq("tenant_id", dispute.getTenantId())
                .and(item -> item.isNull("process_instance_id").or().eq("process_instance_id", ""))
                .set("process_instance_id", response.getData())
                .set("update_time", LocalDateTime.now());
        disputeMapper.update(null, uw);
    }

    private HrLaborDispute findScopedDispute(Long disputeId) {
        if (disputeId == null) {
            return null;
        }
        HrEmployeeReadScope readScope = guardService.employeeReadScope();
        HrGrievanceAccessService.DisputeReadScope disputeScope = grievanceAccess.disputeReadScope();
        return disputeMapper.selectScopedById(
                guardService.currentTenantId(),
                disputeId,
                readScope.scopeMode(),
                readScope.userId(),
                readScope.creator(),
                readScope.departmentIds(),
                disputeScope.allowed(),
                disputeScope.excluded());
    }

    private HrLaborDispute requireScopedDispute(Long disputeId) {
        HrLaborDispute dispute = findScopedDispute(disputeId);
        if (dispute == null) {
            throw new HrBusinessException("FORBIDDEN", "争议不存在或无权访问：" + disputeId);
        }
        return dispute;
    }

    private void applyDto(HrLaborDispute target, HrLaborDisputeDTO dto) {
        if (dto.getDisputeNo() != null) target.setDisputeNo(dto.getDisputeNo());
        if (dto.getApplicantEmployeeId() != null) target.setApplicantEmployeeId(dto.getApplicantEmployeeId());
        if (dto.getApplicantExternalName() != null) target.setApplicantExternalName(dto.getApplicantExternalName());
        if (dto.getApplicantExternalPhone() != null) target.setApplicantExternalPhone(dto.getApplicantExternalPhone());
        if (dto.getDisputeType() != null) target.setDisputeType(dto.getDisputeType());
        if (dto.getClaimAmount() != null) target.setClaimAmount(dto.getClaimAmount());
        if (dto.getClaimDescription() != null) target.setClaimDescription(dto.getClaimDescription());
        if (dto.getOpenedAt() != null) target.setOpenedAt(dto.getOpenedAt());
        if (dto.getRemark() != null) target.setRemark(dto.getRemark());
    }

    private HrLaborDisputeVO toVO(HrLaborDispute entity) {
        HrLaborDisputeVO vo = new HrLaborDisputeVO();
        BeanUtils.copyProperties(entity, vo);
        if (!guardService.isPrivilegedUser() && StringUtils.hasText(vo.getApplicantExternalPhone())) {
            vo.setApplicantExternalPhone(SensitiveUtils.maskByFieldName("phone", vo.getApplicantExternalPhone()));
        }
        return vo;
    }

    private HrDisputeEvidenceVO toEvidenceVO(HrDisputeEvidence entity) {
        HrDisputeEvidenceVO vo = new HrDisputeEvidenceVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private String trimOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private void publishLaborDisputeSubmittedEvent(HrLaborDispute dispute, HrLaborDisputeSubmittedEvent event) {
        try {
            BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                    .eventType("HR_LABOR_DISPUTE_SUBMITTED")
                    .sourceModule("cloudflow-hr")
                    .sourceId(dispute.getId())
                    .tenantId(dispute.getTenantId())
                    .payload(objectMapper.writeValueAsString(event))
                    .build();
            outboxPublisher.publish(envelope);
        } catch (Exception e) {
            throw new HrBusinessException("WORKFLOW_EVENT_PUBLISH_FAILED", "劳动争议流程事件发布失败");
        }
    }
}
