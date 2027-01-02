package com.cloudflow.hr.job;

import com.cloudflow.common.job.annotation.JobHandler;
import com.cloudflow.common.job.model.JobResult;

import com.cloudflow.common.job.annotation.DistributedJob;
import com.cloudflow.common.tenant.support.TenantIterator;
import com.cloudflow.hr.domain.entity.HrEmployeeContract;
import com.cloudflow.hr.domain.vo.employee.HrComplianceAlertVO;
import com.cloudflow.hr.mapper.HrEmployeeContractMapper;
import com.cloudflow.hr.service.HrComplianceAlertService;
import com.cloudflow.hr.service.HrMessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmployeeContractExpireJob {

    private static final String CATEGORY_CONTRACT_EXPIRING = "CONTRACT_EXPIRING";
    private static final String CATEGORY_CONTRACT_EXPIRED = "CONTRACT_EXPIRED";

    private final TenantIterator tenantIterator;
    private final HrEmployeeContractMapper contractMapper;
    private final HrMessageService messageService;
    private final HrComplianceAlertService complianceAlertService;
    private final PlatformTransactionManager transactionManager;

    @JobHandler(value = "employeeContractExpire", desc = "员工合同到期提醒")
    @DistributedJob(name = "hr-employee-contract-expire-job", lockTime = 1800, waitTime = 5)
    public JobResult run() {
        LocalDate today = LocalDate.now();
        LocalDate threshold = today.plusDays(30);
        AtomicInteger expiring = new AtomicInteger();
        AtomicInteger expired = new AtomicInteger();
        List<RuntimeException> failures = new ArrayList<>();
        tenantIterator.forEachActiveTenant(tid -> {
            try {
                expiring.addAndGet(markExpiringContracts(tid, today, threshold));
                expired.addAndGet(markExpiredContracts(tid, today));
            } catch (RuntimeException exception) {
                log.error("HR合同到期扫描租户失败, tenantId={}", tid, exception);
                failures.add(new IllegalStateException("合同到期扫描失败，租户：" + tid, exception));
            }
        });
        if (!failures.isEmpty()) {
            IllegalStateException failure = new IllegalStateException("员工合同到期扫描存在失败租户："
                    + failures.size() + "个");
            failures.forEach(failure::addSuppressed);
            throw failure;
        }
        log.info("HR 合同到期扫描完成: expiring={}, expired={}", expiring.get(), expired.get());
        return JobResult.success(expiring.get() + expired.get(),
                "员工合同到期扫描完成：即将到期" + expiring.get() + "份，已到期" + expired.get() + "份");
    }

    @JobHandler(value = "hrComplianceAlertScan", desc = "扫描用工合规红线预警（双倍工资/试用期/续签/无固定期限）")
    @DistributedJob(name = "hr-compliance-alert-scan-job", lockTime = 1800, waitTime = 5)
    public JobResult scanComplianceAlerts() {
        LocalDate today = LocalDate.now();
        AtomicInteger totalAlerts = new AtomicInteger();
        tenantIterator.forEachActiveTenant(tid -> {
            List<HrComplianceAlertVO> alerts = complianceAlertService.scanTenant(tid, today);
            totalAlerts.addAndGet(alerts.size());
            for (HrComplianceAlertVO alert : alerts) {
                if ("CRITICAL".equals(alert.getSeverity()) || "HIGH".equals(alert.getSeverity())) {
                    messageService.sendToEmployee(
                            tid,
                            alert.getEmployeeId(),
                            "TODO",
                            alert.getTitle(),
                            alert.getDetail(),
                            "/hr/employees",
                            "HR_COMPLIANCE_" + alert.getAlertType(),
                            alert.getContractId() != null ? alert.getContractId() : alert.getEmployeeId());
                }
            }
        });
        log.info("HR 用工合规预警扫描完成: totalAlerts={}", totalAlerts.get());
        return JobResult.success(totalAlerts.get(), "用工合规红线扫描完成：发现" + totalAlerts.get() + "条风险预警");
    }

    private int markExpiringContracts(Long tenantId, LocalDate today, LocalDate threshold) {
        List<HrEmployeeContract> contracts = contractMapper.selectExpiringForJob(tenantId, today, threshold);
        int updated = 0;
        // 每份合同的状态与消息事件共同提交，进程退出或消息登记失败时允许下次扫描重试。
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        for (HrEmployeeContract contract : contracts) {
            Integer changed = transaction.execute(transactionStatus -> {
                int rows = contractMapper.markExpiring(tenantId, contract.getId(), "system", LocalDateTime.now());
                if (rows > 0) {
                    messageService.sendToEmployee(tenantId, contract.getEmployeeId(), CATEGORY_CONTRACT_EXPIRING,
                            "合同即将到期",
                            "合同 " + safe(contract.getContractNo()) + " 将于 " + contract.getEndDate() + " 到期",
                            "/hr/ess/contract", "HR_CONTRACT_EXPIRING", contract.getId());
                }
                return rows;
            });
            updated += changed;
        }
        return updated;
    }

    private int markExpiredContracts(Long tenantId, LocalDate today) {
        List<HrEmployeeContract> contracts = contractMapper.selectExpiredForJob(tenantId, today);
        int updated = 0;
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        for (HrEmployeeContract contract : contracts) {
            Integer changed = transaction.execute(transactionStatus -> {
                int rows = contractMapper.markExpired(tenantId, contract.getId(), "system", LocalDateTime.now());
                if (rows > 0) {
                    messageService.sendToEmployee(tenantId, contract.getEmployeeId(), CATEGORY_CONTRACT_EXPIRED,
                            "合同已到期",
                            "合同 " + safe(contract.getContractNo()) + " 已于 " + contract.getEndDate() + " 到期",
                            "/hr/ess/contract", "HR_CONTRACT_EXPIRED", contract.getId());
                }
                return rows;
            });
            updated += changed;
        }
        return updated;
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
