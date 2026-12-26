package com.cloudflow.oa.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.redis.core.SysConfigHelper;
import com.cloudflow.oa.domain.SysSupplier;
import com.cloudflow.oa.domain.vo.OaIdentityReference;
import com.cloudflow.oa.mapper.OaIdentityReferenceMapper;
import com.cloudflow.oa.mapper.OaOperationsReminderMapper;
import com.cloudflow.oa.service.remote.OaHrQueryClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OaOperationsReminderService {
    private final OaOperationsReminderMapper query;
    private final OaSupplierGovernanceService governance;
    private final OaIdentityReferenceMapper identities;
    private final OaReminderService reminders;
    private final SysConfigHelper config;
    private final OaHrQueryClient hrQueryClient;
    private final OaRemoteReferenceService remoteReferenceService;

    @Audit(name = "提醒供应商周期评分")
    public int supplierScoring() {
        int months = config.getConfigInt("sys.oa.supplier.scorePeriodMonths", 3);
        if (!Set.of(1, 3, 12).contains(months)) throw new IllegalStateException("供应商评分周期须为1、3或12个月");
        LocalDate today = LocalDate.now(); LocalDate current = LocalDate.of(today.getYear(), ((today.getMonthValue() - 1) / months) * months + 1, 1);
        LocalDate start = current.minusMonths(months), end = current.minusDays(1);
        List<SysSupplier> suppliers = query.unscoredSuppliers(OaRecordSupport.tenantId(), start, end);
        if (suppliers.isEmpty()) return 0;
        Long recipient = config.getConfigLong("sys.oa.supplier.qualification.reminderUserId", 1L);
        OaRecordSupport.require(identities.user(recipient, OaRecordSupport.tenantId()), "供应商评分提醒接收人未配置");
        String periodType = months == 12 ? "YEARLY" : months == 3 ? "QUARTERLY" : "MONTHLY";
        for (SysSupplier supplier : suppliers) {
            governance.ensurePendingScorecard(supplier.getSupplierId(), periodType, start, end);
            reminders.send(recipient, "SUPPLIER_SCORING", supplier.getSupplierId().toString(), start + ":" + end, "供应商评分周期已结束", supplier.getSupplierName() + "尚未完成" + start + "至" + end + "期间的评分确认");
        }
        return suppliers.size();
    }

    @Audit(name = "提醒员工填报项目工时")
    public int timesheetFiling() {
        LocalDate end = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusDays(1), start = end.minusDays(6);
        List<OaIdentityReference> employees = findMissingTimesheets(OaRecordSupport.tenantId(), start, end);
        for (OaIdentityReference employee : employees) reminders.send(employee.getUserId(), "TIMESHEET_FILING", employee.getId().toString(), start + ":" + end,
                "项目工时待填报", "请核对并提交" + start + "至" + end + "期间的项目工时；如本周无投入可忽略本次提醒");
        return employees.size();
    }

    private List<OaIdentityReference> findMissingTimesheets(Long tenantId, LocalDate from, LocalDate to) {
        List<Long> projectUsers = query.activeProjectUserIds(tenantId, from, to);
        if (projectUsers == null || projectUsers.isEmpty()) {
            return List.of();
        }
        Set<Long> activeProjectUserSet = new HashSet<>(projectUsers);
        List<Long> submittedList = query.submittedTimesheetEmployeeIds(tenantId, from, to);
        Set<Long> submittedEmployeeSet = submittedList == null ? Set.of() : new HashSet<>(submittedList);

        R<List<OaRemoteModels.EmployeeRefVO>> empRes = hrQueryClient.activeEmployees(tenantId, null, null);
        List<OaRemoteModels.EmployeeRefVO> activeEmployees =
                empRes != null && empRes.isSuccess() && empRes.getData() != null ? empRes.getData() : List.of();
        if (activeEmployees.isEmpty()) {
            return List.of();
        }

        List<OaRemoteModels.EmployeeRefVO> candidates = new ArrayList<>();
        Set<Long> candidateUserIds = new LinkedHashSet<>();
        for (OaRemoteModels.EmployeeRefVO employee : activeEmployees) {
            if (employee == null || employee.getId() == null || employee.getUserId() == null) {
                continue;
            }
            if (activeProjectUserSet.contains(employee.getUserId()) && !submittedEmployeeSet.contains(employee.getId())) {
                candidates.add(employee);
                candidateUserIds.add(employee.getUserId());
            }
        }
        if (candidates.isEmpty()) {
            return List.of();
        }

        Map<Long, OaRemoteModels.UserOptionVO> activeUsers = remoteReferenceService.userMap(tenantId, candidateUserIds, false);
        Set<String> dedup = new LinkedHashSet<>();
        List<OaIdentityReference> missing = new ArrayList<>();
        for (OaRemoteModels.EmployeeRefVO employee : candidates) {
            if (!activeUsers.containsKey(employee.getUserId())) {
                continue;
            }
            String key = employee.getId() + ":" + employee.getUserId();
            if (!dedup.add(key)) {
                continue;
            }
            OaIdentityReference ref = new OaIdentityReference();
            ref.setId(employee.getId());
            ref.setTenantId(tenantId);
            ref.setName(employee.getName());
            ref.setUserId(employee.getUserId());
            missing.add(ref);
        }
        missing.sort(Comparator.comparing(OaIdentityReference::getUserId));
        return missing;
    }
}
