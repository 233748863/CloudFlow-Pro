package com.cloudflow.hr.service;

import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrEmployeeContract;
import com.cloudflow.hr.domain.vo.employee.HrComplianceAlertVO;
import com.cloudflow.hr.mapper.HrEmployeeContractMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * 劳动用工合规红线预警引擎（覆盖未签合同双倍工资红线、试用期到期、合同续签预警、连续两次固定期限转无固定期限提示）。
 */
@Service
@RequiredArgsConstructor
public class HrComplianceAlertService {

    private static final Set<String> INACTIVE_STATUSES = Set.of("RESIGNED", "TERMINATED", "LEFT");

    private final HrEmployeeMapper employeeMapper;
    private final HrEmployeeContractMapper contractMapper;
    private final HrDomainGuardService guardService;

    public List<HrComplianceAlertVO> listCurrentTenantAlerts() {
        return scanTenant(guardService.currentTenantId(), LocalDate.now());
    }

    public List<HrComplianceAlertVO> scanTenant(Long tenantId, LocalDate today) {
        List<Long> activeIds = employeeMapper.selectAllActiveIdsByTenant(tenantId);
        if (activeIds == null || activeIds.isEmpty()) {
            return List.of();
        }
        List<HrEmployee> employees = employeeMapper.selectBatchIds(activeIds);
        List<HrComplianceAlertVO> alerts = new ArrayList<>();
        for (HrEmployee emp : employees) {
            if (emp == null || Integer.valueOf(1).equals(emp.getDeleted())
                    || INACTIVE_STATUSES.contains(String.valueOf(emp.getEmployeeStatus()).toUpperCase())) {
                continue;
            }
            List<HrEmployeeContract> contracts = contractMapper.selectByEmployee(tenantId, emp.getId());
            evaluateEmployee(emp, contracts == null ? List.of() : contracts, today, alerts);
        }
        alerts.sort(Comparator.comparingInt((HrComplianceAlertVO a) -> severityWeight(a.getSeverity()))
                .thenComparingLong(HrComplianceAlertVO::getDaysRemaining));
        return alerts;
    }

    public static void evaluateEmployee(HrEmployee emp,
                                        List<HrEmployeeContract> contracts,
                                        LocalDate today,
                                        List<HrComplianceAlertVO> alerts) {
        // 1. 入职超 25/30 天未签书面劳动合同（双倍工资红线）
        boolean hasSignedContract = contracts.stream().anyMatch(c ->
                c != null && !Integer.valueOf(1).equals(c.getDeleted())
                        && ("SIGNED".equalsIgnoreCase(c.getSignStatus())
                        || "ACTIVE".equalsIgnoreCase(c.getStatus())
                        || "EFFECTIVE".equalsIgnoreCase(c.getStatus())));
        if (!hasSignedContract && emp.getHireDate() != null) {
            long daysSinceHire = ChronoUnit.DAYS.between(emp.getHireDate(), today);
            if (daysSinceHire >= 25) {
                HrComplianceAlertVO alert = baseAlert(emp);
                alert.setAlertType("UNSIGNED_CONTRACT_RISK");
                alert.setSeverity(daysSinceHire >= 30 ? "CRITICAL" : "HIGH");
                alert.setDueDate(emp.getHireDate().plusDays(30));
                alert.setDaysRemaining(30 - daysSinceHire);
                alert.setTitle("未签劳动合同双倍工资红线预警");
                alert.setDetail("员工入职已满 " + daysSinceHire + " 天尚未签署生效劳动合同，依法满 30 天将触发双倍工资赔偿风险");
                alerts.add(alert);
            }
        }

        // 2. 试用期临近到期未转正（提前 15 天）
        if ("PROBATION".equalsIgnoreCase(emp.getEmployeeStatus())) {
            LocalDate probationEnd = emp.getRegularDate() != null
                    ? emp.getRegularDate()
                    : (emp.getHireDate() != null ? emp.getHireDate().plusDays(90) : null);
            if (probationEnd != null) {
                long daysLeft = ChronoUnit.DAYS.between(today, probationEnd);
                if (daysLeft <= 15) {
                    HrComplianceAlertVO alert = baseAlert(emp);
                    alert.setAlertType("PROBATION_EXPIRING");
                    alert.setSeverity(daysLeft <= 7 ? "HIGH" : "MEDIUM");
                    alert.setDueDate(probationEnd);
                    alert.setDaysRemaining(daysLeft);
                    alert.setTitle("试用期即将到期未转正");
                    alert.setDetail(daysLeft < 0
                            ? "试用期已超期 " + Math.abs(daysLeft) + " 天，请尽快办理转正审批"
                            : "距离预计转正日期（" + probationEnd + "）仅剩 " + daysLeft + " 天");
                    alerts.add(alert);
                }
            }
        }

        // 3. 合同到期预警（30天内）及连续两次固定期限合同转无固定期限提示
        long fixedTermCount = 0;
        HrEmployeeContract latestActive = null;
        for (HrEmployeeContract c : contracts) {
            if (c == null || Integer.valueOf(1).equals(c.getDeleted())) {
                continue;
            }
            if (!"OPEN_ENDED".equalsIgnoreCase(c.getContractType())
                    && !"INDEFINITE".equalsIgnoreCase(c.getContractType())
                    && !"NO_FIXED_TERM".equalsIgnoreCase(c.getContractType())) {
                fixedTermCount++;
            }
            if (c.getEndDate() != null && !"TERMINATED".equalsIgnoreCase(c.getStatus())) {
                if (latestActive == null || c.getEndDate().isAfter(latestActive.getEndDate())) {
                    latestActive = c;
                }
            }
        }

        if (latestActive != null && latestActive.getEndDate() != null) {
            long daysLeft = ChronoUnit.DAYS.between(today, latestActive.getEndDate());
            if (daysLeft <= 30) {
                HrComplianceAlertVO alert = baseAlert(emp);
                alert.setAlertType("CONTRACT_EXPIRING");
                alert.setSeverity(daysLeft < 0 ? "CRITICAL" : daysLeft <= 15 ? "HIGH" : "MEDIUM");
                alert.setContractId(latestActive.getId());
                alert.setContractNo(latestActive.getContractNo());
                alert.setDueDate(latestActive.getEndDate());
                alert.setDaysRemaining(daysLeft);
                alert.setTitle(daysLeft < 0 ? "劳动合同已超期未续签" : "劳动合同即将到期");
                alert.setDetail("合同 " + (latestActive.getContractNo() == null ? "#" + latestActive.getId() : latestActive.getContractNo())
                        + (daysLeft < 0 ? " 已过期 " + Math.abs(daysLeft) + " 天" : " 将于 " + latestActive.getEndDate() + " 到期（剩 " + daysLeft + " 天）"));
                alerts.add(alert);
            }
            if (fixedTermCount >= 2 && daysLeft <= 60) {
                HrComplianceAlertVO alert = baseAlert(emp);
                alert.setAlertType("OPEN_ENDED_CONTRACT_REQUIRED");
                alert.setSeverity("HIGH");
                alert.setContractId(latestActive.getId());
                alert.setContractNo(latestActive.getContractNo());
                alert.setDueDate(latestActive.getEndDate());
                alert.setDaysRemaining(daysLeft);
                alert.setTitle("满足无固定期限劳动合同法定条件");
                alert.setDetail("员工已连续签署 " + fixedTermCount + " 次固定期限合同，本次续签依法须提供无固定期限合同选项");
                alerts.add(alert);
            }
        }
    }

    private static HrComplianceAlertVO baseAlert(HrEmployee emp) {
        HrComplianceAlertVO alert = new HrComplianceAlertVO();
        alert.setEmployeeId(emp.getId());
        alert.setEmployeeNo(emp.getEmployeeNo());
        alert.setEmployeeName(emp.getName());
        alert.setDeptId(emp.getDeptId());
        return alert;
    }

    private static int severityWeight(String severity) {
        if ("CRITICAL".equals(severity)) {
            return 0;
        }
        if ("HIGH".equals(severity)) {
            return 1;
        }
        return 2;
    }
}
