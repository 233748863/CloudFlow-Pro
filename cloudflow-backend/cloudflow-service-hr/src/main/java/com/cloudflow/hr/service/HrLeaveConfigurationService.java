package com.cloudflow.hr.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cloudflow.hr.domain.dto.HrLeavePolicyAssignRequest;
import com.cloudflow.hr.domain.dto.HrLeaveTypePayload;
import com.cloudflow.hr.domain.dto.attendance.HrAttendanceCommonQueryDTO;
import com.cloudflow.hr.domain.dto.attendance.HrLeavePeriodPayload;
import com.cloudflow.hr.domain.dto.attendance.HrLeavePolicyDetailPayload;
import com.cloudflow.hr.domain.dto.attendance.HrLeavePolicyPayload;
import com.cloudflow.hr.domain.entity.HrEarnedLeaveSchedule;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrLeaveLedger;
import com.cloudflow.hr.domain.entity.HrLeavePeriod;
import com.cloudflow.hr.domain.entity.HrLeavePolicy;
import com.cloudflow.hr.domain.entity.HrLeavePolicyAssignment;
import com.cloudflow.hr.domain.entity.HrLeavePolicyDetail;
import com.cloudflow.hr.domain.entity.HrLeaveType;
import com.cloudflow.hr.domain.entity.HrTimeRequest;
import com.cloudflow.hr.domain.vo.attendance.HrEarnedLeaveScheduleVO;
import com.cloudflow.hr.domain.vo.attendance.HrLeavePeriodVO;
import com.cloudflow.hr.domain.vo.attendance.HrLeavePolicyAssignmentVO;
import com.cloudflow.hr.domain.vo.attendance.HrLeavePolicyDetailVO;
import com.cloudflow.hr.domain.vo.attendance.HrLeavePolicyVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrEarnedLeaveScheduleMapper;
import com.cloudflow.hr.mapper.HrHMapper;
import com.cloudflow.hr.mapper.HrLeaveLedgerMapper;
import com.cloudflow.hr.mapper.HrLeavePeriodMapper;
import com.cloudflow.hr.mapper.HrLeavePolicyAssignmentMapper;
import com.cloudflow.hr.mapper.HrLeavePolicyDetailMapper;
import com.cloudflow.hr.mapper.HrLeavePolicyMapper;
import com.cloudflow.hr.mapper.HrLeaveTypeMapper;
import com.cloudflow.hr.mapper.HrTimeRequestMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.cloudflow.hr.service.HrRuleSupport.amount;
import static com.cloudflow.hr.service.HrRuleSupport.flag;
import static com.cloudflow.hr.service.HrRuleSupport.tenantId;
import static com.cloudflow.hr.service.HrRuleSupport.userName;

@Service
@RequiredArgsConstructor
public class HrLeaveConfigurationService {

    private final HrLeaveEncashmentComponentService encashmentComponents;
    private final HrRuleSupport support;
    private final HrDomainGuardService guardService;
    private final HrLeaveBusinessService leaveService;
    private final HrLeavePeriodMapper periodMapper;
    private final HrHMapper hMapper;
    private final HrLeavePolicyMapper policyMapper;
    private final HrLeavePolicyDetailMapper detailMapper;
    private final HrLeavePolicyAssignmentMapper assignmentMapper;
    private final HrEarnedLeaveScheduleMapper earnedScheduleMapper;
    private final HrLeaveLedgerMapper ledgerMapper;
    private final HrLeaveTypeMapper typeMapper;
    private final HrTimeRequestMapper requestMapper;
    private final ObjectMapper objectMapper;

    public List<HrLeavePeriodVO> listPeriods(HrAttendanceCommonQueryDTO query) {
        LambdaQueryWrapper<HrLeavePeriod> wrapper = new LambdaQueryWrapper<HrLeavePeriod>()
                .eq(HrLeavePeriod::getTenantId, tenantId())
                .eq(HrLeavePeriod::getDeleted, 0)
                .orderByDesc(HrLeavePeriod::getStartDate);
        if (query != null && StringUtils.hasText(query.getStatus())) {
            wrapper.eq(HrLeavePeriod::getStatus, query.getStatus().trim());
        }
        return periodMapper.selectList(wrapper).stream()
                .map(row -> objectMapper.convertValue(row, HrLeavePeriodVO.class))
                .toList();
    }

    public List<HrLeavePolicyVO> listPolicies(HrAttendanceCommonQueryDTO query) {
        LambdaQueryWrapper<HrLeavePolicy> wrapper = new LambdaQueryWrapper<HrLeavePolicy>()
                .eq(HrLeavePolicy::getTenantId, tenantId())
                .eq(HrLeavePolicy::getDeleted, 0)
                .orderByDesc(HrLeavePolicy::getPolicyId);
        if (query != null && StringUtils.hasText(query.getStatus())) {
            wrapper.eq(HrLeavePolicy::getStatus, query.getStatus().trim());
        }
        return policyMapper.selectList(wrapper).stream()
                .map(row -> objectMapper.convertValue(row, HrLeavePolicyVO.class))
                .toList();
    }

    public List<HrLeavePolicyDetailVO> listPolicyDetails(Long policyId) {
        LambdaQueryWrapper<HrLeavePolicyDetail> wrapper = new LambdaQueryWrapper<HrLeavePolicyDetail>()
                .eq(HrLeavePolicyDetail::getTenantId, tenantId())
                .eq(HrLeavePolicyDetail::getDeleted, 0)
                .orderByAsc(HrLeavePolicyDetail::getDetailId);
        if (policyId != null) {
            wrapper.eq(HrLeavePolicyDetail::getPolicyId, policyId);
        }
        return detailMapper.selectList(wrapper).stream()
                .map(row -> objectMapper.convertValue(row, HrLeavePolicyDetailVO.class))
                .toList();
    }

    public List<HrLeavePolicyAssignmentVO> listPolicyAssignments(Long employeeId, Long policyId, Long periodId) {
        LambdaQueryWrapper<HrLeavePolicyAssignment> wrapper = new LambdaQueryWrapper<HrLeavePolicyAssignment>()
                .eq(HrLeavePolicyAssignment::getTenantId, tenantId())
                .eq(HrLeavePolicyAssignment::getDeleted, 0)
                .orderByDesc(HrLeavePolicyAssignment::getAssignmentId);
        if (employeeId != null) {
            wrapper.eq(HrLeavePolicyAssignment::getEmployeeId, employeeId);
        }
        if (policyId != null) {
            wrapper.eq(HrLeavePolicyAssignment::getPolicyId, policyId);
        }
        if (periodId != null) {
            wrapper.eq(HrLeavePolicyAssignment::getLeavePeriodId, periodId);
        }
        return assignmentMapper.selectList(wrapper).stream()
                .map(row -> objectMapper.convertValue(row, HrLeavePolicyAssignmentVO.class))
                .toList();
    }

    public List<HrEarnedLeaveScheduleVO> listEarnedSchedules(Long employeeId, Long leaveTypeId) {
        LambdaQueryWrapper<HrEarnedLeaveSchedule> wrapper = new LambdaQueryWrapper<HrEarnedLeaveSchedule>()
                .eq(HrEarnedLeaveSchedule::getTenantId, tenantId())
                .orderByDesc(HrEarnedLeaveSchedule::getScheduleDate);
        if (employeeId != null) {
            wrapper.eq(HrEarnedLeaveSchedule::getEmployeeId, employeeId);
        }
        if (leaveTypeId != null) {
            wrapper.eq(HrEarnedLeaveSchedule::getLeaveTypeId, leaveTypeId);
        }
        return earnedScheduleMapper.selectList(wrapper).stream()
                .map(row -> objectMapper.convertValue(row, HrEarnedLeaveScheduleVO.class))
                .toList();
    }

    public Long savePeriod(Long periodId, HrLeavePeriodPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PERIOD", "请填写有效的周期名称和日期范围");
        }
        HrLeavePeriod entity = objectMapper.convertValue(payload, HrLeavePeriod.class);
        return savePeriod(periodId, entity);
    }

    public Long savePeriod(Long periodId, HrLeavePeriod payload) {
        if (payload == null || !StringUtils.hasText(payload.getPeriodName()) || payload.getStartDate() == null
                || payload.getEndDate() == null || payload.getEndDate().isBefore(payload.getStartDate())) {
            throw new HrBusinessException("INVALID_PERIOD", "请填写有效的周期名称和日期范围");
        }
        return support.locked("leave-configuration", () -> {
            if (payload.getStatus() == null) payload.setStatus("OPEN");
            if (!List.of("OPEN", "CLOSED").contains(payload.getStatus())) {
                throw new HrBusinessException("INVALID_STATUS", "假期周期状态无效");
            }
            if (periodMapper.countOverlappingExcluding(tenantId(), periodId, payload.getStartDate(), payload.getEndDate()) > 0) {
                throw new HrBusinessException("PERIOD_OVERLAP", "假期周期日期不可重叠");
            }
            LocalDateTime now = LocalDateTime.now();
            if (flag(payload.getDefaultFlag())) {
                periodMapper.update(null, new LambdaUpdateWrapper<HrLeavePeriod>()
                        .eq(HrLeavePeriod::getTenantId, tenantId())
                        .set(HrLeavePeriod::getDefaultFlag, 0));
            }
            if (periodId == null) {
                payload.setPeriodId(null);
                payload.setTenantId(tenantId());
                if (payload.getDefaultFlag() == null) payload.setDefaultFlag(0);
                payload.setDeleted(0);
                payload.setVersion(0);
                payload.setCreateBy(userName());
                payload.setUpdateBy(userName());
                payload.setCreateTime(now);
                payload.setUpdateTime(now);
                periodMapper.insert(payload);
                guardService.writeAuditLog("hr_leave_period", payload.getPeriodId(), "CREATE", null, payload);
                return payload.getPeriodId();
            }
            HrLeavePeriod current = periodMapper.selectLocked(periodId, tenantId());
            if (current == null || !Objects.equals(tenantId(), current.getTenantId()) || flag(current.getDeleted())) {
                throw new HrBusinessException("PERIOD_NOT_FOUND", "假期周期不存在");
            }
            assertPeriodMutable(current, payload, hMapper.pendingLeave(tenantId(), periodId),
                    ledgerMapper.selectCount(new LambdaQueryWrapper<HrLeaveLedger>()
                            .eq(HrLeaveLedger::getTenantId, tenantId())
                            .eq(HrLeaveLedger::getLeavePeriodId, periodId)));
            HrLeavePeriod before = objectMapper.convertValue(current, HrLeavePeriod.class);
            current.setPeriodName(payload.getPeriodName());
            current.setStartDate(payload.getStartDate());
            current.setEndDate(payload.getEndDate());
            if (payload.getDefaultFlag() != null) current.setDefaultFlag(payload.getDefaultFlag());
            current.setStatus(payload.getStatus());
            if (payload.getRemark() != null) current.setRemark(payload.getRemark());
            current.setUpdateBy(userName());
            current.setUpdateTime(now);
            periodMapper.updateById(current);
            guardService.writeAuditLog("hr_leave_period", periodId, "UPDATE", before, current);
            return periodId;
        });
    }

    static void assertPeriodMutable(HrLeavePeriod current, HrLeavePeriod payload, long pendingOvertimes, long ledgerCount) {
        if (Objects.equals(current.getStartDate(), payload.getStartDate())
                && Objects.equals(current.getEndDate(), payload.getEndDate())
                && Objects.equals(current.getStatus(), payload.getStatus())) return;
        if (pendingOvertimes > 0) throw new HrBusinessException("OVERTIME_SETTLEMENT_PENDING", "假期周期存在未结算加班调休，不能修改日期或状态");
        if (ledgerCount > 0) throw new HrBusinessException("PERIOD_IN_USE", "已有台账的周期不可直接修改日期或状态，关闭由结转任务完成");
    }

    public Long savePolicy(Long policyId, HrLeavePolicyPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_POLICY", "政策编码和名称不能为空");
        }
        return savePolicy(policyId, objectMapper.convertValue(payload, HrLeavePolicy.class));
    }

    public Long savePolicy(Long policyId, HrLeavePolicy payload) {
        if (payload == null || !StringUtils.hasText(payload.getPolicyCode()) || !StringUtils.hasText(payload.getPolicyName())) {
            throw new HrBusinessException("INVALID_POLICY", "政策编码和名称不能为空");
        }
        return support.locked("leave-configuration", () -> {
            if (payload.getStatus() == null) payload.setStatus("DRAFT");
            if (!List.of("DRAFT", "ACTIVE", "INACTIVE").contains(payload.getStatus())) {
                throw new HrBusinessException("INVALID_STATUS", "政策状态无效");
            }
            LocalDateTime now = LocalDateTime.now();
            if (policyId == null) {
                payload.setPolicyId(null);
                payload.setTenantId(tenantId());
                payload.setDeleted(0);
                payload.setVersion(0);
                payload.setCreateBy(userName());
                payload.setUpdateBy(userName());
                payload.setCreateTime(now);
                payload.setUpdateTime(now);
                policyMapper.insert(payload);
                guardService.writeAuditLog("hr_leave_policy", payload.getPolicyId(), "CREATE", null, payload);
                return payload.getPolicyId();
            }
            HrLeavePolicy existing = requirePolicy(policyId);
            HrLeavePolicy before = objectMapper.convertValue(existing, HrLeavePolicy.class);
            existing.setPolicyCode(payload.getPolicyCode());
            existing.setPolicyName(payload.getPolicyName());
            if (payload.getDescription() != null) existing.setDescription(payload.getDescription());
            existing.setStatus(payload.getStatus());
            existing.setUpdateBy(userName());
            existing.setUpdateTime(now);
            policyMapper.updateById(existing);
            guardService.writeAuditLog("hr_leave_policy", policyId, "UPDATE", before, existing);
            return policyId;
        });
    }

    public void saveDetailsFromPayloads(Long policyId, List<HrLeavePolicyDetailPayload> payloads) {
        List<HrLeavePolicyDetail> details = payloads == null ? List.of() : payloads.stream()
                .map(p -> objectMapper.convertValue(p, HrLeavePolicyDetail.class))
                .toList();
        saveDetails(policyId, details);
    }

    public void saveDetails(Long policyId, List<HrLeavePolicyDetail> details) {
        if (details == null || details.isEmpty()) throw new HrBusinessException("EMPTY_POLICY", "政策至少需要一种假期额度");
        support.locked("leave-configuration", () -> {
            requirePolicy(policyId);
            if (assignmentMapper.selectCount(new LambdaQueryWrapper<HrLeavePolicyAssignment>()
                    .eq(HrLeavePolicyAssignment::getTenantId, tenantId())
                    .eq(HrLeavePolicyAssignment::getPolicyId, policyId)
                    .eq(HrLeavePolicyAssignment::getDeleted, 0)) > 0) {
                throw new HrBusinessException("POLICY_IN_USE", "已分配的政策请保留历史明细，并新建政策调整");
            }
            Set<Long> types = new HashSet<>();
            LocalDateTime now = LocalDateTime.now();
            for (HrLeavePolicyDetail detail : details) {
                HrLeaveType type = requireType(detail.getLeaveTypeId());
                if (!types.add(type.getId()) || detail.getAnnualDays() == null || detail.getAnnualDays().signum() < 0
                        || (!flag(type.getAllowOverAllocationFlag()) && type.getMaxDaysPerYear() != null
                        && detail.getAnnualDays().compareTo(type.getMaxDaysPerYear()) > 0)) {
                    throw new HrBusinessException("INVALID_POLICY_DETAIL", "政策假期不可重复，额度须在允许范围内");
                }
                List<HrLeavePolicyDetail> current = detailMapper.selectList(new LambdaQueryWrapper<HrLeavePolicyDetail>()
                        .eq(HrLeavePolicyDetail::getTenantId, tenantId())
                        .eq(HrLeavePolicyDetail::getPolicyId, policyId)
                        .eq(HrLeavePolicyDetail::getLeaveTypeId, type.getId()));
                if (current.isEmpty()) {
                    HrLeavePolicyDetail row = new HrLeavePolicyDetail();
                    row.setTenantId(tenantId());
                    row.setPolicyId(policyId);
                    row.setLeaveTypeId(type.getId());
                    row.setAnnualDays(amount(detail.getAnnualDays()));
                    row.setDeleted(0);
                    row.setVersion(0);
                    row.setCreateBy(userName());
                    row.setUpdateBy(userName());
                    row.setCreateTime(now);
                    row.setUpdateTime(now);
                    detailMapper.insert(row);
                } else {
                    HrLeavePolicyDetail existing = current.get(0);
                    existing.setAnnualDays(amount(detail.getAnnualDays()));
                    existing.setDeleted(0);
                    existing.setUpdateBy(userName());
                    existing.setUpdateTime(now);
                    detailMapper.updateById(existing);
                }
            }
            detailMapper.update(null, new LambdaUpdateWrapper<HrLeavePolicyDetail>()
                    .eq(HrLeavePolicyDetail::getTenantId, tenantId())
                    .eq(HrLeavePolicyDetail::getPolicyId, policyId)
                    .notIn(HrLeavePolicyDetail::getLeaveTypeId, types)
                    .set(HrLeavePolicyDetail::getDeleted, 1));
            return null;
        });
    }

    public int assign(HrLeavePolicyAssignRequest payload) {
        if (payload == null || !List.of("PERIOD", "JOINING_DATE").contains(payload.getAssignmentBasis())) {
            throw new HrBusinessException("INVALID_ASSIGNMENT", "请选择按周期或按入职日分配");
        }
        HrLeavePolicy policy = requirePolicy(payload.getPolicyId());
        HrLeavePeriod period = requirePeriod(payload.getPeriodId());
        if (!"ACTIVE".equals(policy.getStatus()) || !"OPEN".equals(period.getStatus())) {
            throw new HrBusinessException("INACTIVE_POLICY", "政策须已启用且周期须开放");
        }
        List<HrEmployee> employees = support.selectEmployees(payload);
        if (employees.isEmpty()) throw new HrBusinessException("NO_EMPLOYEES", "筛选范围内没有可分配员工");
        int count = 0;
        for (HrEmployee employee : employees) {
            count += support.locked("leave-policy:" + employee.getId() + ":" + period.getPeriodId(), () -> {
                if (assignmentMapper.countByEmployeeAndPeriod(tenantId(), employee.getId(), period.getPeriodId()) > 0) return 0;
                LocalDate from = payload.getEffectiveFrom() == null ? period.getStartDate() : payload.getEffectiveFrom();
                LocalDate to = payload.getEffectiveTo() == null ? period.getEndDate() : payload.getEffectiveTo();
                if ("JOINING_DATE".equals(payload.getAssignmentBasis()) && employee.getHireDate() != null
                        && employee.getHireDate().isAfter(from)) {
                    from = employee.getHireDate();
                }
                if (from.isBefore(period.getStartDate()) || to.isAfter(period.getEndDate()) || to.isBefore(from)) {
                    throw new HrBusinessException("INVALID_EFFECTIVE_DATE", "分配生效日期须在假期周期内");
                }
                HrLeavePolicyAssignment assignment = new HrLeavePolicyAssignment();
                assignment.setTenantId(tenantId());
                assignment.setEmployeeId(employee.getId());
                assignment.setPolicyId(policy.getPolicyId());
                assignment.setLeavePeriodId(period.getPeriodId());
                assignment.setAssignmentBasis(payload.getAssignmentBasis());
                assignment.setEffectiveFrom(from);
                assignment.setEffectiveTo(to);
                assignment.setCarryForwardFlag(flag(payload.getCarryForwardFlag()) ? 1 : 0);
                assignment.setAllocatedFlag(0);
                assignment.setStatus("ACTIVE");
                assignment.setDeleted(0);
                assignment.setVersion(0);
                assignment.setCreateBy(userName());
                assignment.setCreateTime(LocalDateTime.now());
                assignmentMapper.insert(assignment);
                support.audit("LEAVE_POLICY", assignment.getAssignmentId(), "ASSIGN",
                        Map.of("employeeId", employee.getId(), "policyId", policy.getPolicyId()));
                return 1;
            });
        }
        leaveService.allocatePolicies(LocalDate.now());
        return count;
    }

    public Long saveType(Long typeId, HrLeaveTypePayload payload) {
        if (payload == null || !StringUtils.hasText(payload.getLeaveCode()) || !StringUtils.hasText(payload.getLeaveName())
                || !List.of("DAY", "HOUR").contains(String.valueOf(payload.getUnit()))) {
            throw new HrBusinessException("INVALID_LEAVE_TYPE", "请填写假期编码、名称及DAY/HOUR单位");
        }
        return support.locked("leave-configuration", () -> {
            HrLeaveType existing = null;
            if (typeId != null) {
                existing = requireType(typeId);
                if (!Objects.equals(existing.getUnit(), payload.getUnit())
                        && (ledgerMapper.countByLeaveType(tenantId(), typeId) > 0
                        || requestMapper.countByLeaveType(tenantId(), typeId) > 0)) {
                    throw new HrBusinessException("LEAVE_UNIT_IN_USE", "已有请假申请或台账的假期不能更改数量单位");
                }
            }
            for (BigDecimal limit : new BigDecimal[]{payload.getMaxDaysPerYear(), payload.getMaxContinuousDays(), payload.getMaxCarryForwardDays()}) {
                if (limit != null && limit.signum() < 0) throw new HrBusinessException("INVALID_LEAVE_LIMIT", "假期数量上限不能为负数");
            }
            if (payload.getApplicableAfterDays() != null && payload.getApplicableAfterDays() < 0
                    || payload.getCarryForwardExpireDays() != null && payload.getCarryForwardExpireDays() <= 0) {
                throw new HrBusinessException("INVALID_LEAVE_LIMIT", "入职等待天数不可为负，结转有效天数须为正数");
            }
            if (flag(payload.getPartialPaidFlag()) && (payload.getSalaryFractionPerDay() == null
                    || payload.getSalaryFractionPerDay().signum() < 0 || payload.getSalaryFractionPerDay().compareTo(BigDecimal.ONE) > 0)) {
                throw new HrBusinessException("INVALID_SALARY_FRACTION", "部分带薪比例须为0至1");
            }
            if (flag(payload.getEarnedLeaveFlag()) && !List.of("MONTHLY", "QUARTERLY", "HALF_YEARLY", "YEARLY").contains(String.valueOf(payload.getEarnedLeaveFrequency()))) {
                throw new HrBusinessException("INVALID_ACCRUAL_FREQUENCY", "请选择有效的累积频率");
            }
            if (payload.getRoundingMode() == null) payload.setRoundingMode("NONE");
            if (!List.of("NONE", "HALF_DAY", "FULL_DAY").contains(payload.getRoundingMode())
                    || "HOUR".equals(payload.getUnit()) && !"NONE".equals(payload.getRoundingMode())) {
                throw new HrBusinessException("INVALID_ROUNDING", "小时假保留两位小数，天数假可按半天或全天取整");
            }
            if (flag(payload.getEncashmentFlag()) && payload.getEncashmentComponentId() == null) {
                throw new HrBusinessException("ENCASHMENT_COMPONENT_REQUIRED", "折现假期须指定薪酬项");
            }
            if (flag(payload.getEncashmentFlag())) {
                encashmentComponents.requireComponent(payload.getEncashmentComponentId());
            }
            Map<String, Object> fields = support.configurationPayload(payload, "id");
            preserveTypeDefaults(fields);
            LocalDateTime now = LocalDateTime.now();
            if (typeId == null) {
                HrLeaveType row = objectMapper.convertValue(fields, HrLeaveType.class);
                row.setId(null);
                row.setTenantId(tenantId());
                if (row.getStatus() == null) row.setStatus(1);
                if (row.getVersion() == null) row.setVersion(0);
                row.setCreateTime(now);
                row.setUpdateTime(now);
                typeMapper.insert(row);
                guardService.writeAuditLog("hr_leave_type", row.getId(), "CREATE", null, row);
                return row.getId();
            }
            Map<String, Object> merged = new LinkedHashMap<>(support.configurationPayload(existing, "id"));
            merged.putAll(fields);
            HrLeaveType updated = objectMapper.convertValue(merged, HrLeaveType.class);
            updated.setId(typeId);
            updated.setTenantId(tenantId());
            updated.setVersion(existing.getVersion());
            updated.setCreateTime(existing.getCreateTime());
            updated.setUpdateTime(now);
            typeMapper.updateById(updated);
            guardService.writeAuditLog("hr_leave_type", typeId, "UPDATE", existing, updated);
            return typeId;
        });
    }

    static void preserveTypeDefaults(Map<String, Object> fields) {
        for (String field : List.of("needQuota", "isPaid", "applicableAfterDays", "carryForwardFlag", "earnedLeaveFlag",
                "earnedLeaveFrequency", "encashmentFlag", "lwpFlag", "partialPaidFlag", "salaryFractionPerDay",
                "compensatoryFlag", "optionalLeaveFlag", "includeHolidayFlag", "allowNegativeFlag",
                "allowOverAllocationFlag", "needAttachmentFlag", "status")) {
            if (fields.get(field) == null) fields.remove(field);
        }
    }

    private HrLeavePeriod requirePeriod(Long id) {
        HrLeavePeriod row = id == null ? null : periodMapper.selectById(id);
        if (row == null || !Objects.equals(tenantId(), row.getTenantId()) || flag(row.getDeleted())) {
            throw new HrBusinessException("PERIOD_NOT_FOUND", "假期周期不存在");
        }
        return row;
    }

    private HrLeavePolicy requirePolicy(Long id) {
        HrLeavePolicy row = id == null ? null : policyMapper.selectById(id);
        if (row == null || !Objects.equals(tenantId(), row.getTenantId()) || flag(row.getDeleted())) {
            throw new HrBusinessException("POLICY_NOT_FOUND", "假期政策不存在");
        }
        return row;
    }

    private HrLeaveType requireType(Long id) {
        HrLeaveType row = id == null ? null : typeMapper.selectById(id);
        if (row == null || !Objects.equals(tenantId(), row.getTenantId())) {
            throw new HrBusinessException("LEAVE_TYPE_NOT_FOUND", "假期类型不存在");
        }
        return row;
    }
}
