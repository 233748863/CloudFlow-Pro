package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.redis.config.RuntimeSysConfigService;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.cloudflow.hr.client.WorkflowServiceClient;
import com.cloudflow.hr.client.dto.ProcessStartDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentSuccessionPlanDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentSuccessionPlanQueryDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentSuccessorDTO;
import com.cloudflow.hr.domain.entity.HrTalentSuccessionPlan;
import com.cloudflow.hr.domain.entity.HrTalentSuccessor;
import com.cloudflow.hr.domain.vo.talent.HrTalentSuccessionPlanListVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentSuccessionPlanVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentSuccessorVO;
import com.cloudflow.hr.event.HrTalentSuccessionSubmittedEvent;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrTalentSuccessionPlanMapper;
import com.cloudflow.hr.mapper.HrTalentSuccessorMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrHException;
import com.cloudflow.hr.service.HrHSupport;
import com.cloudflow.hr.service.IHrTalentSuccessionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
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
public class HrTalentSuccessionServiceImpl implements IHrTalentSuccessionService {

    private final HrTalentSuccessionPlanMapper planMapper;
    private final HrTalentSuccessorMapper successorMapper;
    private final HrDomainGuardService guardService;
    private final ObjectMapper objectMapper;
    private final WorkflowServiceClient workflowServiceClient;
    private final OutboxPublisher outboxPublisher;
    private final RuntimeSysConfigService runtimeSysConfigService;
    private final HrHSupport hrSupport;

    @Override
    @Audit(name = "新增继任计划", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public Long createPlan(HrTalentSuccessionPlanDTO dto) {
        HrTalentSuccessionPlan plan = new HrTalentSuccessionPlan();
        applyPlanDto(plan, dto);
        plan.setTenantId(guardService.currentTenantId());
        plan.setStatus(StringUtils.hasText(plan.getStatus()) ? plan.getStatus() : "DRAFT");
        plan.setDeleted(0);
        plan.setCreateBy(guardService.currentUserName());
        plan.setUpdateBy(guardService.currentUserName());
        plan.setCreateTime(LocalDateTime.now());
        plan.setUpdateTime(LocalDateTime.now());
        if (!StringUtils.hasText(plan.getPlanNo())) {
            plan.setPlanNo("SP-" + System.currentTimeMillis());
        }
        planMapper.insert(plan);
        guardService.writeAuditLog("hr_talent_succession_plan", plan.getId(), "CREATE", null, plan);
        return plan.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新继任计划", providedSnapshots = true, highRisk = true)
    public void updatePlan(Long planId, HrTalentSuccessionPlanDTO dto) {
        HrTalentSuccessionPlan existing = requirePlan(planId);
        HrTalentSuccessionPlan snapshot = new HrTalentSuccessionPlan();
        BeanUtils.copyProperties(existing, snapshot);
        applyPlanDto(existing, dto);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (planMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "继任计划已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_talent_succession_plan", planId, "UPDATE", snapshot, existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "删除继任计划", providedSnapshots = true, highRisk = true)
    public void deletePlan(Long planId) {
        HrTalentSuccessionPlan existing = findPlan(planId);
        if (existing == null) {
            return;
        }
        HrTalentSuccessionPlan snapshot = new HrTalentSuccessionPlan();
        BeanUtils.copyProperties(existing, snapshot);
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (planMapper.updateById(existing) != 1) {
            throw HrHException.conflict("DELETE_CONFLICT", "继任计划已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_talent_succession_plan", planId, "DELETE", snapshot, null);
    }

    @Override
    public PageResult<HrTalentSuccessionPlanListVO> pagePlans(HrTalentSuccessionPlanQueryDTO query) {
        int pageNum = (query == null || query.getPageNum() == null || query.getPageNum() < 1) ? 1 : query.getPageNum();
        int pageSize = (query == null || query.getPageSize() == null || query.getPageSize() < 1)
                ? 20 : Math.min(query.getPageSize(), 200);
        IPage<HrTalentSuccessionPlan> page = planMapper.selectPlanPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                trimOrNull(query == null ? null : query.getKeyword()),
                trimOrNull(query == null ? null : query.getStatus()),
                query == null ? null : query.getPositionId(),
                query == null ? null : query.getIncumbentEmployeeId(),
                query == null ? null : query.getKeyRoleFlag(),
                trimOrNull(query == null ? null : query.getRiskLevel()),
                query == null ? null : query.getOwnerId());
        List<HrTalentSuccessionPlanListVO> items = page.getRecords().stream().map(this::toListVO).toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public HrTalentSuccessionPlanVO getPlan(Long planId) {
        HrTalentSuccessionPlan plan = findPlan(planId);
        if (plan == null) {
            return null;
        }
        HrTalentSuccessionPlanVO vo = new HrTalentSuccessionPlanVO();
        BeanUtils.copyProperties(plan, vo);
        List<HrTalentSuccessorVO> successors = successorMapper.selectByPlan(guardService.currentTenantId(), planId)
                .stream()
                .map(this::toSuccessorVO)
                .toList();
        vo.setSuccessors(successors);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addSuccessor(Long planId, HrTalentSuccessorDTO dto) {
        requirePlan(planId);
        Long employeeId = dto.getEmployeeId();
        long tenantId = guardService.currentTenantId();
        if (successorMapper.countByPlanAndEmployee(tenantId, planId, employeeId) > 0) {
            throw new HrBusinessException("DUPLICATE_SUCCESSOR", "该员工已是本计划继任人：" + employeeId);
        }
        HrTalentSuccessor successor = objectMapper.convertValue(dto, HrTalentSuccessor.class);
        successor.setTenantId(tenantId);
        successor.setPlanId(planId);
        successor.setStatus(StringUtils.hasText(successor.getStatus()) ? successor.getStatus() : "ACTIVE");
        successor.setDeleted(0);
        successor.setCreateBy(guardService.currentUserName());
        successor.setUpdateBy(guardService.currentUserName());
        successor.setCreateTime(LocalDateTime.now());
        successor.setUpdateTime(LocalDateTime.now());
        successorMapper.insert(successor);
        return successor.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "删除继任人", providedSnapshots = true, highRisk = true)
    public void removeSuccessor(Long successorId) {
        HrTalentSuccessor existing = successorMapper.selectById(successorId);
        if (existing == null || Integer.valueOf(1).equals(existing.getDeleted())
                || !Objects.equals(existing.getTenantId(), guardService.currentTenantId())) {
            return;
        }
        HrTalentSuccessor snapshot = new HrTalentSuccessor();
        BeanUtils.copyProperties(existing, snapshot);
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (successorMapper.updateById(existing) != 1) {
            throw HrHException.conflict("DELETE_CONFLICT", "继任人记录已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_talent_successor", successorId, "DELETE", snapshot, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String publish(Long planId) {
        HrTalentSuccessionPlan plan = requirePlan(planId);
        if (!"DRAFT".equals(plan.getStatus())) {
            throw new HrBusinessException("PLAN_STATUS_INVALID", "继任计划状态 " + plan.getStatus() + " 不允许发起发布审批");
        }
        long tenantId = guardService.currentTenantId();
        if (successorMapper.countActiveByPlan(tenantId, planId) == 0) {
            throw new HrBusinessException("NO_SUCCESSOR", "继任计划必须至少提名一名继任人后才能发布");
        }

        UpdateWrapper<HrTalentSuccessionPlan> uw = new UpdateWrapper<>();
        uw.eq("id", planId).eq("tenant_id", tenantId).eq("status", "DRAFT")
                .set("status", "IN_PROGRESS")
                .set("update_time", LocalDateTime.now());
        if (planMapper.update(null, uw) != 1) {
            throw new HrBusinessException("PLAN_STATUS_INVALID", "继任计划已提交，请刷新后重试");
        }
        HrTalentSuccessionSubmittedEvent event = new HrTalentSuccessionSubmittedEvent();
        event.setPlanId(planId);
        event.setPlanNo(plan.getPlanNo());
        event.setSubmittedAt(LocalDateTime.now());
        publishTalentSuccessionSubmittedEvent(plan, event);
        log.info("继任计划发布已提交，planId={}", planId);
        return null;
    }

    public void startTalentSuccessionWorkflow(HrTalentSuccessionPlan plan) {
        ProcessStartDTO dto = new ProcessStartDTO();
        dto.setTenantId(plan.getTenantId());
        dto.setProcessDefinitionKey(runtimeSysConfigService.getString(
                SysConfigKeys.HR_TALENT_SUCCESSION_PROCESS_KEY,
                "wf_hr_talent_succession"));
        dto.setBusinessType("HR_TALENT_SUCCESSION");
        dto.setBusinessId(plan.getId());
        dto.setBusinessNo(plan.getPlanNo());
        dto.setProcessTitle("继任计划发布-" + plan.getPlanName());
        dto.setStartUserId(hrSupport.linkedUser(hrSupport.employee(plan.getOwnerId())));
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("planId", plan.getId());
        vars.put("planName", plan.getPlanName());
        vars.put("positionId", plan.getPositionId());
        dto.setVariables(vars);
        R<String> response = workflowServiceClient.startProcess(dto);
        if (response == null || !response.isSuccess() || !StringUtils.hasText(response.getData())) {
            String msg = response == null ? "Workflow 服务无响应" : response.getMsg();
            throw new HrBusinessException("WORKFLOW_START_FAILED", "继任计划发布流程启动失败：" + msg);
        }
        UpdateWrapper<HrTalentSuccessionPlan> uw = new UpdateWrapper<>();
        uw.eq("id", plan.getId()).eq("tenant_id", plan.getTenantId())
                .and(item -> item.isNull("process_instance_id").or().eq("process_instance_id", ""))
                .set("process_instance_id", response.getData())
                .set("update_time", LocalDateTime.now());
        planMapper.update(null, uw);
        log.info("继任计划发布已提交，planId={}, processInstanceId={}", plan.getId(), response.getData());
    }

    private HrTalentSuccessionPlan findPlan(Long planId) {
        if (planId == null) {
            return null;
        }
        HrTalentSuccessionPlan plan = planMapper.selectById(planId);
        if (plan == null || Integer.valueOf(1).equals(plan.getDeleted())
                || !Objects.equals(plan.getTenantId(), guardService.currentTenantId())) {
            return null;
        }
        return plan;
    }

    private HrTalentSuccessionPlan requirePlan(Long planId) {
        HrTalentSuccessionPlan plan = findPlan(planId);
        if (plan == null) {
            throw new HrBusinessException("PLAN_NOT_FOUND", "继任计划不存在：" + planId);
        }
        return plan;
    }

    private void applyPlanDto(HrTalentSuccessionPlan target, HrTalentSuccessionPlanDTO dto) {
        if (dto.getPlanNo() != null) target.setPlanNo(dto.getPlanNo());
        if (dto.getPlanName() != null) target.setPlanName(dto.getPlanName());
        if (dto.getPositionId() != null) target.setPositionId(dto.getPositionId());
        if (dto.getIncumbentEmployeeId() != null) target.setIncumbentEmployeeId(dto.getIncumbentEmployeeId());
        if (dto.getKeyRoleFlag() != null) target.setKeyRoleFlag(dto.getKeyRoleFlag());
        if (dto.getRiskLevel() != null) target.setRiskLevel(dto.getRiskLevel());
        if (dto.getRetentionRisk() != null) target.setRetentionRisk(dto.getRetentionRisk());
        if (dto.getDescription() != null) target.setDescription(dto.getDescription());
        if (dto.getOwnerId() != null) target.setOwnerId(dto.getOwnerId());
        if (dto.getStatus() != null) target.setStatus(dto.getStatus());
    }

    private HrTalentSuccessionPlanListVO toListVO(HrTalentSuccessionPlan entity) {
        HrTalentSuccessionPlanListVO vo = new HrTalentSuccessionPlanListVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private HrTalentSuccessorVO toSuccessorVO(HrTalentSuccessor entity) {
        HrTalentSuccessorVO vo = new HrTalentSuccessorVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private String trimOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private void publishTalentSuccessionSubmittedEvent(HrTalentSuccessionPlan plan, HrTalentSuccessionSubmittedEvent event) {
        try {
            BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                    .eventType("HR_TALENT_SUCCESSION_SUBMITTED")
                    .sourceModule("cloudflow-hr")
                    .sourceId(plan.getId())
                    .tenantId(plan.getTenantId())
                    .payload(objectMapper.writeValueAsString(event))
                    .build();
            outboxPublisher.publish(envelope);
        } catch (Exception e) {
            throw new HrBusinessException("WORKFLOW_EVENT_PUBLISH_FAILED", "继任计划流程事件发布失败");
        }
    }
}
