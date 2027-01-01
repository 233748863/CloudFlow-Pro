package com.cloudflow.hr.payrollaudit.service;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrPayrollBatch;
import com.cloudflow.hr.domain.entity.HrPayrollBatchEmployee;
import com.cloudflow.hr.domain.entity.HrPayrollPeriod;
import com.cloudflow.hr.domain.entity.HrSalarySlip;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrBankCardMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrPayrollBatchEmployeeMapper;
import com.cloudflow.hr.mapper.HrPayrollBatchMapper;
import com.cloudflow.hr.mapper.HrPayrollPeriodMapper;
import com.cloudflow.hr.mapper.HrSalarySlipMapper;
import com.cloudflow.hr.payrollaudit.entity.HrPayrollVarianceAudit;
import com.cloudflow.hr.payrollaudit.entity.HrPayrollVarianceItem;
import com.cloudflow.hr.payrollaudit.mapper.HrPayrollVarianceAuditMapper;
import com.cloudflow.hr.payrollaudit.mapper.HrPayrollVarianceItemMapper;
import com.cloudflow.hr.payrollaudit.vo.PayrollAttributionLineVO;
import com.cloudflow.hr.payrollaudit.vo.PayrollVarianceAuditVO;
import com.cloudflow.hr.payrollaudit.vo.PayrollVarianceItemVO;
import com.cloudflow.hr.service.HrOrgDirectoryService;
import com.cloudflow.hr.service.HrRuleSupport;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * V2-HR-05 发薪前环比异常波动自动审计与确定性归因穿透核心领域服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HrPayrollVarianceAuditService {

    public static final BigDecimal DEFAULT_WARN_PCT_THRESHOLD = new BigDecimal("15.00");
    public static final BigDecimal DEFAULT_WARN_ABS_THRESHOLD = new BigDecimal("2000.00");

    public static final String STATUS_BLOCKED = "BLOCKED";
    public static final String STATUS_PENDING_CONFIRM = "PENDING_CONFIRM";
    public static final String STATUS_PASSED = "PASSED";

    public static final String SEVERITY_BLOCKER = "BLOCKER";
    public static final String SEVERITY_WARNING = "WARNING";
    public static final String SEVERITY_INFO = "INFO";

    public static final String CATEGORY_BLOCKER = "BLOCKER";
    public static final String CATEGORY_NEW_HIRE = "NEW_HIRE";
    public static final String CATEGORY_OFFBOARD = "OFFBOARD";
    public static final String CATEGORY_SPIKE = "SPIKE";
    public static final String CATEGORY_DROP = "DROP";
    public static final String CATEGORY_NORMAL = "NORMAL";

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");
    private static final int MAX_REASON_LENGTH = 500;

    private final HrPayrollVarianceAuditMapper auditMapper;
    private final HrPayrollVarianceItemMapper itemMapper;
    private final HrPayrollBatchMapper batchMapper;
    private final HrPayrollBatchEmployeeMapper batchEmployeeMapper;
    private final HrSalarySlipMapper salarySlipMapper;
    private final HrPayrollPeriodMapper periodMapper;
    private final HrBankCardMapper bankCardMapper;
    private final HrEmployeeMapper employeeMapper;
    private final HrOrgDirectoryService orgDirectoryService;
    private final HrRuleSupport support;
    private final ObjectMapper objectMapper;

    /**
     * 生成或重算指定算薪批次的环比差异审计报告与逐人确定性归因明细。
     */
    @Transactional(rollbackFor = Exception.class)
    public PayrollVarianceAuditVO generateOrRefresh(Long batchId,
                                                    BigDecimal customWarnPct,
                                                    BigDecimal customWarnAbs) {
        Long tenantId = HrRuleSupport.tenantId();
        String operator = HrRuleSupport.userName();
        HrPayrollBatch batch = requireAccessibleBatch(tenantId, batchId);
        if (!List.of("CALCULATED", "FAILED").contains(batch.getStatus())) {
            throw new HrBusinessException(
                    "PAYROLL_AUDIT_BATCH_STATE_INVALID",
                    "仅已核算或计算异常的算薪批次允许生成/重算差异审计，当前状态：" + batch.getStatus()
            );
        }

        HrPayrollVarianceAudit existingAudit = auditMapper.selectByBatchId(tenantId, batchId);
        BigDecimal warnPct = resolveThreshold(
                customWarnPct,
                existingAudit != null ? existingAudit.getWarnPctThreshold() : null,
                DEFAULT_WARN_PCT_THRESHOLD,
                "高波动百分比阈值"
        );
        BigDecimal warnAbs = resolveThreshold(
                customWarnAbs,
                existingAudit != null ? existingAudit.getWarnAbsThreshold() : null,
                DEFAULT_WARN_ABS_THRESHOLD,
                "高波动绝对差额阈值"
        );

        HrPayrollPeriod currentPeriod = batch.getPayrollPeriodId() == null
                ? null
                : periodMapper.selectById(batch.getPayrollPeriodId());
        LocalDate currentPeriodEndDate = currentPeriod != null ? currentPeriod.getEndDate() : null;

        HrPayrollBatch baselineBatch = auditMapper.selectLatestBaselineBatch(
                tenantId, batchId, currentPeriodEndDate, batch.getPostingDate());
        Long baselineBatchId = baselineBatch != null ? baselineBatch.getBatchId() : null;

        List<HrPayrollBatchEmployee> batchEmployees = safeList(
                batchEmployeeMapper.selectByBatchIdOrderEmployeeAsc(tenantId, batchId));
        List<HrSalarySlip> currSlips = safeList(
                salarySlipMapper.selectActiveByBatchId(tenantId, batchId));
        List<HrSalarySlip> prevSlips = baselineBatchId == null
                ? Collections.emptyList()
                : safeList(salarySlipMapper.selectActiveByBatchId(tenantId, baselineBatchId));

        Map<Long, List<HrPayrollBatchEmployee>> batchRowsByEmp = new LinkedHashMap<>();
        for (HrPayrollBatchEmployee row : batchEmployees) {
            if (row != null && row.getEmployeeId() != null) {
                batchRowsByEmp.computeIfAbsent(row.getEmployeeId(), k -> new ArrayList<>()).add(row);
            }
        }

        Map<Long, List<HrSalarySlip>> currSlipsByEmp = new LinkedHashMap<>();
        for (HrSalarySlip slip : currSlips) {
            if (slip != null && slip.getEmployeeId() != null) {
                currSlipsByEmp.computeIfAbsent(slip.getEmployeeId(), k -> new ArrayList<>()).add(slip);
            }
        }

        Map<Long, HrSalarySlip> prevSlipByEmp = new LinkedHashMap<>();
        for (HrSalarySlip slip : prevSlips) {
            if (slip != null && slip.getEmployeeId() != null) {
                prevSlipByEmp.putIfAbsent(slip.getEmployeeId(), slip);
            }
        }

        Set<Long> currEmployeeIds = new LinkedHashSet<>();
        currEmployeeIds.addAll(batchRowsByEmp.keySet());
        currEmployeeIds.addAll(currSlipsByEmp.keySet());

        Set<Long> allEmployeeIds = new LinkedHashSet<>();
        allEmployeeIds.addAll(currEmployeeIds);
        allEmployeeIds.addAll(prevSlipByEmp.keySet());

        String currentPeriodMonth = resolveCurrentPeriodMonth(currSlips, currentPeriod);
        Set<Long> activeCardEmployeeIds = loadActiveCardEmployeeIds(tenantId, currEmployeeIds);
        Set<Long> duplicatePeriodEmployeeIds = loadDuplicatePeriodEmployeeIds(
                tenantId, batchId, currentPeriodMonth, currEmployeeIds);
        Map<Long, HrEmployee> employeeMap = loadEmployeeMap(tenantId, allEmployeeIds);
        Map<Long, String> deptNameMap = loadDeptNameMap(tenantId, employeeMap.values());

        LocalDateTime now = LocalDateTime.now();
        List<HrPayrollVarianceItem> items = new ArrayList<>();
        int blockerCount = 0;
        int warningCount = 0;
        int infoCount = 0;
        BigDecimal prevTotalGross = ZERO;
        BigDecimal currTotalGross = ZERO;
        BigDecimal prevTotalNet = ZERO;
        BigDecimal currTotalNet = ZERO;

        for (Long employeeId : allEmployeeIds) {
            List<HrPayrollBatchEmployee> empBatchRows = batchRowsByEmp.getOrDefault(employeeId, Collections.emptyList());
            List<HrSalarySlip> empCurrSlips = currSlipsByEmp.getOrDefault(employeeId, Collections.emptyList());
            HrSalarySlip currSlip = empCurrSlips.isEmpty() ? null : empCurrSlips.get(0);
            HrSalarySlip prevSlip = prevSlipByEmp.get(employeeId);

            HrEmployee empInfo = employeeMap.get(employeeId);
            String employeeName = resolveEmployeeName(employeeId, empBatchRows, empInfo);
            String deptName = resolveDeptName(empInfo, deptNameMap);

            BigDecimal prevGross = prevSlip != null ? PayrollAttributionCalculator.scale2(prevSlip.getGrossTotal()) : ZERO;
            BigDecimal currGross = currSlip != null ? PayrollAttributionCalculator.scale2(currSlip.getGrossTotal()) : ZERO;
            BigDecimal prevTax = resolveSlipTax(prevSlip);
            BigDecimal currTax = resolveSlipTax(currSlip);
            BigDecimal prevNet = prevSlip != null ? PayrollAttributionCalculator.scale2(prevSlip.getNetTotal()) : ZERO;
            BigDecimal currNet = currSlip != null ? PayrollAttributionCalculator.scale2(currSlip.getNetTotal()) : ZERO;

            prevTotalGross = PayrollAttributionCalculator.scale2(prevTotalGross.add(prevGross));
            currTotalGross = PayrollAttributionCalculator.scale2(currTotalGross.add(currGross));
            prevTotalNet = PayrollAttributionCalculator.scale2(prevTotalNet.add(prevNet));
            currTotalNet = PayrollAttributionCalculator.scale2(currTotalNet.add(currNet));

            BigDecimal grossDelta = PayrollAttributionCalculator.scale2(currGross.subtract(prevGross));
            BigDecimal netDelta = PayrollAttributionCalculator.scale2(currNet.subtract(prevNet));
            BigDecimal grossDeltaPct = calcDeltaPct(grossDelta, prevGross);
            BigDecimal netDeltaPct = calcDeltaPct(netDelta, prevNet);

            List<String> blockerReasons = collectBlockerReasons(
                    employeeId,
                    empBatchRows,
                    empCurrSlips,
                    currSlip,
                    currNet,
                    activeCardEmployeeIds,
                    duplicatePeriodEmployeeIds
            );

            String severity;
            String changeCategory;
            String reasonSummary;

            if (!blockerReasons.isEmpty()) {
                severity = SEVERITY_BLOCKER;
                changeCategory = CATEGORY_BLOCKER;
                reasonSummary = String.join("；", blockerReasons);
                blockerCount++;
            } else if (currSlip == null && prevSlip != null) {
                severity = SEVERITY_WARNING;
                changeCategory = CATEGORY_OFFBOARD;
                String skipNote = extractSkippedMessage(empBatchRows);
                reasonSummary = StringUtils.hasText(skipNote)
                        ? "本期未生成工资单（跳过：" + skipNote + "），上期实发 ¥" + prevNet.toPlainString()
                        : "上期在册本期未入批（疑似离职或停薪），请核实离职结算或停发依据";
                warningCount++;
            } else if (currSlip != null && prevSlip == null) {
                severity = SEVERITY_WARNING;
                changeCategory = CATEGORY_NEW_HIRE;
                reasonSummary = "上期无基线工资单（新入职或首次入批），请核实入职折算与薪资结构";
                warningCount++;
            } else if (currSlip == null) {
                severity = SEVERITY_WARNING;
                changeCategory = CATEGORY_NEW_HIRE;
                String skipNote = extractSkippedMessage(empBatchRows);
                reasonSummary = StringUtils.hasText(skipNote)
                        ? "本期跳过算薪未生成工资单：" + skipNote
                        : "本期未生成有效工资单，请核实员工算薪资格";
                warningCount++;
            } else {
                boolean netPctHit = netDeltaPct.abs().compareTo(warnPct) >= 0;
                boolean grossPctHit = grossDeltaPct.abs().compareTo(warnPct) >= 0;
                boolean netAbsHit = netDelta.abs().compareTo(warnAbs) >= 0;
                boolean grossAbsHit = grossDelta.abs().compareTo(warnAbs) >= 0;
                if (netPctHit || grossPctHit || netAbsHit || grossAbsHit) {
                    severity = SEVERITY_WARNING;
                    boolean upward = netDelta.signum() > 0
                            || (netDelta.signum() == 0 && grossDelta.signum() >= 0);
                    changeCategory = upward ? CATEGORY_SPIKE : CATEGORY_DROP;
                    reasonSummary = buildWarningReason(
                            netDelta, netDeltaPct, grossDelta, grossDeltaPct, warnPct, warnAbs);
                    warningCount++;
                } else {
                    severity = SEVERITY_INFO;
                    changeCategory = CATEGORY_NORMAL;
                    reasonSummary = netDelta.signum() == 0
                            ? "与上期实发持平"
                            : "环比波动在阈值范围内（实发 " + formatSigned(netDelta) + " 元，"
                            + formatSigned(netDeltaPct) + "%）";
                    infoCount++;
                }
            }

            List<PayrollAttributionLineVO> attributions = PayrollAttributionCalculator.buildAttributions(prevSlip, currSlip);
            BigDecimal attrSum = PayrollAttributionCalculator.sumNetImpacts(attributions);
            if (attrSum.compareTo(netDelta) != 0) {
                throw new HrBusinessException(
                        "PAYROLL_ATTRIBUTION_UNBALANCED",
                        "确定性归因守恒校验失败：员工 " + employeeId + " 分项和=" + attrSum + "，netDelta=" + netDelta
                );
            }

            HrPayrollVarianceItem item = new HrPayrollVarianceItem();
            item.setTenantId(tenantId);
            item.setBatchId(batchId);
            item.setEmployeeId(employeeId);
            item.setEmployeeName(employeeName);
            item.setDeptName(deptName);
            item.setSalarySlipId(currSlip != null ? currSlip.getId() : null);
            item.setPrevSalarySlipId(prevSlip != null ? prevSlip.getId() : null);
            item.setChangeCategory(changeCategory);
            item.setSeverity(severity);
            item.setReasonSummary(truncate(reasonSummary, MAX_REASON_LENGTH));
            item.setPrevGross(prevGross);
            item.setCurrGross(currGross);
            item.setPrevTax(prevTax);
            item.setCurrTax(currTax);
            item.setPrevNet(prevNet);
            item.setCurrNet(currNet);
            item.setNetDelta(netDelta);
            item.setNetDeltaPct(netDeltaPct);
            item.setAttributionJson(serializeAttributions(attributions));
            item.setConfirmedFlag(0);
            item.setDeleted(0);
            item.setVersion(0);
            item.setCreateBy(operator);
            item.setCreateTime(now);
            item.setUpdateBy(operator);
            item.setUpdateTime(now);
            items.add(item);
        }

        int confirmedWarningCount = 0;
        String auditStatus = resolveAuditStatus(blockerCount, warningCount, confirmedWarningCount);
        BigDecimal totalGrossDelta = PayrollAttributionCalculator.scale2(currTotalGross.subtract(prevTotalGross));
        BigDecimal totalNetDelta = PayrollAttributionCalculator.scale2(currTotalNet.subtract(prevTotalNet));

        HrPayrollVarianceAudit audit = existingAudit != null ? existingAudit : new HrPayrollVarianceAudit();
        audit.setTenantId(tenantId);
        audit.setBatchId(batchId);
        audit.setBaselineBatchId(baselineBatchId);
        audit.setWarnPctThreshold(warnPct);
        audit.setWarnAbsThreshold(warnAbs);
        audit.setBlockerCount(blockerCount);
        audit.setWarningCount(warningCount);
        audit.setConfirmedWarningCount(confirmedWarningCount);
        audit.setInfoCount(infoCount);
        audit.setPrevTotalGross(prevTotalGross);
        audit.setCurrTotalGross(currTotalGross);
        audit.setTotalGrossDelta(totalGrossDelta);
        audit.setPrevTotalNet(prevTotalNet);
        audit.setCurrTotalNet(currTotalNet);
        audit.setTotalNetDelta(totalNetDelta);
        audit.setAuditStatus(auditStatus);
        audit.setAuditedTime(now);
        audit.setUpdateBy(operator);
        audit.setUpdateTime(now);

        if (existingAudit == null) {
            audit.setDeleted(0);
            audit.setVersion(0);
            audit.setCreateBy(operator);
            audit.setCreateTime(now);
            auditMapper.insert(audit);
        } else {
            auditMapper.updateAuditRecord(audit);
            itemMapper.deleteByAuditId(tenantId, audit.getAuditId());
        }

        items.sort(itemComparator());
        for (HrPayrollVarianceItem item : items) {
            item.setAuditId(audit.getAuditId());
            itemMapper.insert(item);
        }

        Map<String, Object> auditDetail = new LinkedHashMap<>();
        auditDetail.put("auditId", audit.getAuditId());
        auditDetail.put("baselineBatchId", baselineBatchId);
        auditDetail.put("blockerCount", blockerCount);
        auditDetail.put("warningCount", warningCount);
        auditDetail.put("infoCount", infoCount);
        auditDetail.put("auditStatus", auditStatus);
        support.audit("PAYROLL_VARIANCE_AUDIT", batchId, "GENERATE", auditDetail);

        return toAuditVO(audit, batch, baselineBatch, items);
    }

    /**
     * 读取指定算薪批次的环比差异审计报告；若尚未生成且批次已核算，则自动触发首次生成。
     */
    @Transactional(rollbackFor = Exception.class)
    public PayrollVarianceAuditVO getAudit(Long batchId, String severityFilter, Boolean unconfirmedOnly) {
        Long tenantId = HrRuleSupport.tenantId();
        HrPayrollBatch batch = requireAccessibleBatch(tenantId, batchId);
        HrPayrollVarianceAudit audit = auditMapper.selectByBatchId(tenantId, batchId);
        if (audit == null) {
            if (List.of("CALCULATED", "FAILED").contains(batch.getStatus())) {
                PayrollVarianceAuditVO generated = generateOrRefresh(batchId, null, null);
                return filterAuditVO(generated, severityFilter, unconfirmedOnly);
            }
            throw new HrBusinessException(
                    "PAYROLL_BATCH_NOT_CALCULATED",
                    "当前算薪批次尚未生成差异审计报告，请先执行算薪核算"
            );
        }

        String normalizedSeverity = normalizeSeverityFilter(severityFilter);
        List<HrPayrollVarianceItem> items = safeList(itemMapper.selectByAuditId(
                tenantId, audit.getAuditId(), normalizedSeverity, unconfirmedOnly));
        HrPayrollBatch baselineBatch = audit.getBaselineBatchId() == null
                ? null
                : batchMapper.selectById(audit.getBaselineBatchId());
        return toAuditVO(audit, batch, baselineBatch, items);
    }

    /**
     * 单条高波动预警人工核实签注确认，自动重算主表已确认数与门禁态。
     */
    @Transactional(rollbackFor = Exception.class)
    public PayrollVarianceAuditVO confirmItem(Long batchId, Long itemId, String remark) {
        Long tenantId = HrRuleSupport.tenantId();
        String operator = HrRuleSupport.userName();
        String trimmedRemark = requireValidRemark(remark);

        HrPayrollBatch batch = requireAccessibleBatch(tenantId, batchId);
        assertBatchConfirmable(batch);

        HrPayrollVarianceAudit audit = auditMapper.selectByBatchId(tenantId, batchId);
        if (audit == null) {
            throw new HrBusinessException("VARIANCE_AUDIT_NOT_FOUND", "当前批次尚未生成差异审计报告");
        }
        HrPayrollVarianceItem item = itemMapper.selectByBatchAndItemId(tenantId, batchId, itemId);
        if (item == null || !Objects.equals(item.getAuditId(), audit.getAuditId())) {
            throw new HrBusinessException("VARIANCE_ITEM_NOT_FOUND", "差异审计明细不存在");
        }
        if (SEVERITY_BLOCKER.equals(item.getSeverity())) {
            throw new HrBusinessException(
                    "BLOCKER_CANNOT_CONFIRM",
                    "红线阻断项禁止人工跳过确认，必须先修正源数据并重算批次"
            );
        }
        if (!SEVERITY_WARNING.equals(item.getSeverity())) {
            throw new HrBusinessException("VARIANCE_ITEM_NOT_WARNING", "仅高波动预警项需要人工核实确认");
        }

        LocalDateTime now = LocalDateTime.now();
        itemMapper.confirmItem(tenantId, batchId, itemId, trimmedRemark, operator, now, operator, now);
        refreshAuditConfirmProgress(tenantId, audit, operator, now);

        Map<String, Object> auditDetail = new LinkedHashMap<>();
        auditDetail.put("itemId", itemId);
        auditDetail.put("employeeId", item.getEmployeeId());
        auditDetail.put("remark", trimmedRemark);
        auditDetail.put("auditStatus", audit.getAuditStatus());
        support.audit("PAYROLL_VARIANCE_AUDIT", batchId, "CONFIRM_ITEM", auditDetail);

        return reloadAuditVO(tenantId, batch, audit);
    }

    /**
     * 批量核实签注确认多条高波动预警项。
     */
    @Transactional(rollbackFor = Exception.class)
    public PayrollVarianceAuditVO batchConfirm(Long batchId, List<Long> itemIds, String remark) {
        Long tenantId = HrRuleSupport.tenantId();
        String operator = HrRuleSupport.userName();
        String trimmedRemark = requireValidRemark(remark);
        if (itemIds == null || itemIds.isEmpty()) {
            throw new HrBusinessException("INVALID_PARAMETER", "请选择需要确认的预警明细");
        }

        HrPayrollBatch batch = requireAccessibleBatch(tenantId, batchId);
        assertBatchConfirmable(batch);

        HrPayrollVarianceAudit audit = auditMapper.selectByBatchId(tenantId, batchId);
        if (audit == null) {
            throw new HrBusinessException("VARIANCE_AUDIT_NOT_FOUND", "当前批次尚未生成差异审计报告");
        }

        List<Long> distinctIds = new ArrayList<>(new LinkedHashSet<>(itemIds));
        List<HrPayrollVarianceItem> targets = safeList(
                itemMapper.selectByBatchAndItemIds(tenantId, batchId, distinctIds));
        if (targets.size() != distinctIds.size()) {
            throw new HrBusinessException("VARIANCE_ITEM_NOT_FOUND", "部分待确认差异明细不存在或不属于当前批次");
        }
        for (HrPayrollVarianceItem target : targets) {
            if (SEVERITY_BLOCKER.equals(target.getSeverity())) {
                throw new HrBusinessException(
                        "BLOCKER_CANNOT_CONFIRM",
                        "所选明细包含红线阻断项（" + target.getEmployeeName() + "），禁止人工跳过确认"
                );
            }
            if (!SEVERITY_WARNING.equals(target.getSeverity())) {
                throw new HrBusinessException(
                        "VARIANCE_ITEM_NOT_WARNING",
                        "仅高波动预警项支持签注确认：" + target.getEmployeeName()
                );
            }
        }

        LocalDateTime now = LocalDateTime.now();
        itemMapper.confirmItemsBatch(tenantId, batchId, distinctIds, trimmedRemark, operator, now, operator, now);
        refreshAuditConfirmProgress(tenantId, audit, operator, now);

        Map<String, Object> auditDetail = new LinkedHashMap<>();
        auditDetail.put("itemIds", distinctIds);
        auditDetail.put("remark", trimmedRemark);
        auditDetail.put("auditStatus", audit.getAuditStatus());
        support.audit("PAYROLL_VARIANCE_AUDIT", batchId, "BATCH_CONFIRM", auditDetail);

        return reloadAuditVO(tenantId, batch, audit);
    }

    /**
     * 提交发薪前置强门禁断言：存在任一 BLOCKER 或未确认 WARNING 直接阻断提交！
     */
    public void assertPassedForSubmit(Long batchId) {
        Long tenantId = HrRuleSupport.tenantId();
        HrPayrollVarianceAudit audit = auditMapper.selectByBatchId(tenantId, batchId);
        int blockers;
        int warnings;
        int confirmedWarnings;
        String status;
        if (audit == null) {
            PayrollVarianceAuditVO generated = generateOrRefresh(batchId, null, null);
            blockers = safeInt(generated.getBlockerCount());
            warnings = safeInt(generated.getWarningCount());
            confirmedWarnings = safeInt(generated.getConfirmedWarningCount());
            status = generated.getAuditStatus();
        } else {
            blockers = safeInt(audit.getBlockerCount());
            warnings = safeInt(audit.getWarningCount());
            confirmedWarnings = safeInt(audit.getConfirmedWarningCount());
            status = audit.getAuditStatus();
        }

        if (blockers > 0 || STATUS_BLOCKED.equals(status)) {
            throw new HrBusinessException(
                    "PAYROLL_VARIANCE_AUDIT_NOT_PASSED",
                    String.format("发薪前差异审计未通过：存在 %d 项红线阻断（负实发/算薪失败/重复工资单/缺银行卡），请修正源数据并重算后再提交", blockers)
            );
        }
        if (confirmedWarnings < warnings || !STATUS_PASSED.equals(status)) {
            int remaining = Math.max(0, warnings - confirmedWarnings);
            throw new HrBusinessException(
                    "PAYROLL_VARIANCE_AUDIT_NOT_PASSED",
                    String.format("发薪前差异审计未通过：尚有 %d 项高波动预警未完成人工核实签注确认，请核验后再提交", remaining)
            );
        }
    }

    /**
     * 批量加载批次审计摘要映射，供批次列表与详情展示门禁状态徽标（零 N+1）。
     */
    public Map<Long, HrPayrollVarianceAudit> loadAuditSummaryMap(Collection<Long> batchIds) {
        if (batchIds == null || batchIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Long tenantId = HrRuleSupport.tenantId();
        List<Long> distinctIds = new ArrayList<>(new LinkedHashSet<>(batchIds));
        Map<Long, HrPayrollVarianceAudit> map = new HashMap<>();
        for (int offset = 0; offset < distinctIds.size(); offset += 500) {
            List<Long> chunk = distinctIds.subList(offset, Math.min(offset + 500, distinctIds.size()));
            List<HrPayrollVarianceAudit> rows = safeList(auditMapper.selectByBatchIds(tenantId, chunk));
            for (HrPayrollVarianceAudit row : rows) {
                if (row != null && row.getBatchId() != null) {
                    map.put(row.getBatchId(), row);
                }
            }
        }
        return map;
    }

    private void refreshAuditConfirmProgress(Long tenantId,
                                             HrPayrollVarianceAudit audit,
                                             String operator,
                                             LocalDateTime now) {
        int confirmedWarnings = itemMapper.countConfirmedWarnings(tenantId, audit.getAuditId());
        int blockers = safeInt(audit.getBlockerCount());
        int warnings = safeInt(audit.getWarningCount());
        String nextStatus = resolveAuditStatus(blockers, warnings, confirmedWarnings);
        audit.setConfirmedWarningCount(confirmedWarnings);
        audit.setAuditStatus(nextStatus);
        audit.setUpdateBy(operator);
        audit.setUpdateTime(now);
        auditMapper.updateConfirmProgress(tenantId, audit.getAuditId(), confirmedWarnings, nextStatus, operator, now);
    }

    private PayrollVarianceAuditVO reloadAuditVO(Long tenantId,
                                                 HrPayrollBatch batch,
                                                 HrPayrollVarianceAudit audit) {
        HrPayrollVarianceAudit latest = auditMapper.selectByBatchId(tenantId, batch.getBatchId());
        HrPayrollVarianceAudit effective = latest != null ? latest : audit;
        List<HrPayrollVarianceItem> items = safeList(
                itemMapper.selectByAuditId(tenantId, effective.getAuditId(), null, null));
        HrPayrollBatch baselineBatch = effective.getBaselineBatchId() == null
                ? null
                : batchMapper.selectById(effective.getBaselineBatchId());
        return toAuditVO(effective, batch, baselineBatch, items);
    }

    private HrPayrollBatch requireAccessibleBatch(Long tenantId, Long batchId) {
        if (batchId == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "算薪批次 ID 不能为空");
        }
        HrPayrollBatch batch = batchMapper.selectById(batchId);
        if (batch == null || HrRuleSupport.flag(batch.getDeleted())
                || !Objects.equals(batch.getTenantId(), tenantId)) {
            throw new HrBusinessException("BATCH_NOT_FOUND", "薪资批次不存在");
        }
        List<HrPayrollBatchEmployee> members = safeList(
                batchEmployeeMapper.selectByBatchIdOrderEmployeeAsc(tenantId, batchId));
        if (!members.isEmpty()) {
            List<Long> memberEmpIds = new ArrayList<>();
            for (HrPayrollBatchEmployee member : members) {
                if (member != null && member.getEmployeeId() != null) {
                    memberEmpIds.add(member.getEmployeeId());
                }
            }
            Set<Long> allowed = support.accessibleEmployeeIds(memberEmpIds);
            for (Long empId : memberEmpIds) {
                if (allowed == null || !allowed.contains(empId)) {
                    throw new HrBusinessException("FORBIDDEN", "无权查看或操作该薪资批次");
                }
            }
        } else {
            Integer scope = UserContext.getDsType();
            if (scope != null && scope != 0 && !Objects.equals(batch.getCreateBy(), HrRuleSupport.userName())) {
                throw new HrBusinessException("FORBIDDEN", "无权查看或操作该薪资批次");
            }
        }
        return batch;
    }

    private void assertBatchConfirmable(HrPayrollBatch batch) {
        if (!List.of("CALCULATED", "FAILED").contains(batch.getStatus())) {
            throw new HrBusinessException(
                    "PAYROLL_AUDIT_LOCKED",
                    "当前批次状态（" + batch.getStatus() + "）已锁定或未核算，不可变更差异审计签注"
            );
        }
    }

    private List<String> collectBlockerReasons(Long employeeId,
                                               List<HrPayrollBatchEmployee> empBatchRows,
                                               List<HrSalarySlip> empCurrSlips,
                                               HrSalarySlip currSlip,
                                               BigDecimal currNet,
                                               Set<Long> activeCardEmployeeIds,
                                               Set<Long> duplicatePeriodEmployeeIds) {
        List<String> reasons = new ArrayList<>();
        for (HrPayrollBatchEmployee row : empBatchRows) {
            if ("FAILED".equals(row.getCalcStatus())) {
                String err = StringUtils.hasText(row.getErrorMessage()) ? "：" + row.getErrorMessage() : "";
                reasons.add("员工算薪失败" + err);
            } else if ("PENDING".equals(row.getCalcStatus())) {
                reasons.add("员工尚未完成算薪计算");
            }
        }
        if (empCurrSlips.size() > 1 || empBatchRows.size() > 1 || duplicatePeriodEmployeeIds.contains(employeeId)) {
            reasons.add("同算薪周期存在重复工资单");
        }
        if (currSlip != null && currNet.compareTo(BigDecimal.ZERO) <= 0) {
            reasons.add("本期实发工资 ≤ 0（¥" + currNet.toPlainString() + "），存在负薪或零薪红线风险");
        }
        if (currSlip != null && !activeCardEmployeeIds.contains(employeeId)) {
            reasons.add("缺失有效发薪银行卡（hr_bank_card 无启用账户）");
        }
        return reasons;
    }

    private Set<Long> loadActiveCardEmployeeIds(Long tenantId, Collection<Long> employeeIds) {
        if (employeeIds == null || employeeIds.isEmpty()) {
            return Collections.emptySet();
        }
        List<Long> ids = bankCardMapper.selectEmployeeIdsWithActiveCard(tenantId, employeeIds);
        return ids == null ? Collections.emptySet() : new HashSet<>(ids);
    }

    private Set<Long> loadDuplicatePeriodEmployeeIds(Long tenantId,
                                                     Long batchId,
                                                     String periodMonth,
                                                     Collection<Long> employeeIds) {
        if (!StringUtils.hasText(periodMonth) || employeeIds == null || employeeIds.isEmpty()) {
            return Collections.emptySet();
        }
        List<Long> ids = auditMapper.selectDuplicatePeriodMonthEmployeeIds(
                tenantId, batchId, periodMonth, employeeIds);
        return ids == null ? Collections.emptySet() : new HashSet<>(ids);
    }

    private Map<Long, HrEmployee> loadEmployeeMap(Long tenantId, Collection<Long> employeeIds) {
        if (employeeIds == null || employeeIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> idList = new ArrayList<>(employeeIds);
        List<HrEmployee> rows = safeList(employeeMapper.selectByIdsOrDepts(tenantId, idList, null));
        Map<Long, HrEmployee> map = new HashMap<>();
        for (HrEmployee emp : rows) {
            if (emp != null && emp.getId() != null) {
                map.put(emp.getId(), emp);
            }
        }
        return map;
    }

    private Map<Long, String> loadDeptNameMap(Long tenantId, Collection<HrEmployee> employees) {
        Set<Long> deptIds = new LinkedHashSet<>();
        for (HrEmployee emp : employees) {
            if (emp != null && emp.getDeptId() != null) {
                deptIds.add(emp.getDeptId());
            }
        }
        if (deptIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            Map<Long, String> names = orgDirectoryService.findDeptNames(tenantId, deptIds);
            return names != null ? names : Collections.emptyMap();
        } catch (RuntimeException failure) {
            log.warn("获取员工部门名称失败，已降级为空字符串 tenantId={}, message={}", tenantId, failure.getMessage());
            return Collections.emptyMap();
        }
    }

    private PayrollVarianceAuditVO toAuditVO(HrPayrollVarianceAudit audit,
                                             HrPayrollBatch batch,
                                             HrPayrollBatch baselineBatch,
                                             List<HrPayrollVarianceItem> items) {
        PayrollVarianceAuditVO vo = new PayrollVarianceAuditVO();
        vo.setAuditId(audit.getAuditId());
        vo.setBatchId(audit.getBatchId());
        vo.setBatchNo(batch != null ? batch.getBatchNo() : null);
        vo.setBatchStatus(batch != null ? batch.getStatus() : null);
        vo.setBaselineBatchId(audit.getBaselineBatchId());
        vo.setBaselineBatchNo(baselineBatch != null ? baselineBatch.getBatchNo() : null);
        vo.setWarnPctThreshold(PayrollAttributionCalculator.scale2(audit.getWarnPctThreshold()));
        vo.setWarnAbsThreshold(PayrollAttributionCalculator.scale2(audit.getWarnAbsThreshold()));

        int blockers = safeInt(audit.getBlockerCount());
        int warnings = safeInt(audit.getWarningCount());
        int confirmed = safeInt(audit.getConfirmedWarningCount());
        int infos = safeInt(audit.getInfoCount());

        vo.setBlockerCount(blockers);
        vo.setWarningCount(warnings);
        vo.setConfirmedWarningCount(confirmed);
        vo.setUnconfirmedWarningCount(Math.max(0, warnings - confirmed));
        vo.setInfoCount(infos);
        vo.setTotalEmployeeCount(blockers + warnings + infos);
        vo.setPrevTotalGross(PayrollAttributionCalculator.scale2(audit.getPrevTotalGross()));
        vo.setCurrTotalGross(PayrollAttributionCalculator.scale2(audit.getCurrTotalGross()));
        vo.setTotalGrossDelta(PayrollAttributionCalculator.scale2(audit.getTotalGrossDelta()));
        vo.setPrevTotalNet(PayrollAttributionCalculator.scale2(audit.getPrevTotalNet()));
        vo.setCurrTotalNet(PayrollAttributionCalculator.scale2(audit.getCurrTotalNet()));
        vo.setTotalNetDelta(PayrollAttributionCalculator.scale2(audit.getTotalNetDelta()));
        vo.setTotalNetDeltaPct(calcDeltaPct(vo.getTotalNetDelta(), vo.getPrevTotalNet()));
        vo.setAuditStatus(audit.getAuditStatus());
        vo.setCanSubmit(STATUS_PASSED.equals(audit.getAuditStatus()) && blockers == 0 && confirmed >= warnings);
        vo.setAuditedTime(audit.getAuditedTime());

        List<PayrollVarianceItemVO> itemVOs = new ArrayList<>();
        for (HrPayrollVarianceItem item : safeList(items)) {
            itemVOs.add(toItemVO(item));
        }
        vo.setItems(itemVOs);
        return vo;
    }

    private PayrollVarianceItemVO toItemVO(HrPayrollVarianceItem item) {
        PayrollVarianceItemVO vo = new PayrollVarianceItemVO();
        vo.setItemId(item.getItemId());
        vo.setAuditId(item.getAuditId());
        vo.setBatchId(item.getBatchId());
        vo.setEmployeeId(item.getEmployeeId());
        vo.setEmployeeName(item.getEmployeeName());
        vo.setDeptName(item.getDeptName() == null ? "" : item.getDeptName());
        vo.setSalarySlipId(item.getSalarySlipId());
        vo.setPrevSalarySlipId(item.getPrevSalarySlipId());
        vo.setChangeCategory(item.getChangeCategory());
        vo.setSeverity(item.getSeverity());
        vo.setReasonSummary(item.getReasonSummary());

        BigDecimal prevGross = PayrollAttributionCalculator.scale2(item.getPrevGross());
        BigDecimal currGross = PayrollAttributionCalculator.scale2(item.getCurrGross());
        BigDecimal prevTax = PayrollAttributionCalculator.scale2(item.getPrevTax());
        BigDecimal currTax = PayrollAttributionCalculator.scale2(item.getCurrTax());
        BigDecimal prevNet = PayrollAttributionCalculator.scale2(item.getPrevNet());
        BigDecimal currNet = PayrollAttributionCalculator.scale2(item.getCurrNet());
        BigDecimal netDelta = PayrollAttributionCalculator.scale2(item.getNetDelta());

        vo.setPrevGross(prevGross);
        vo.setCurrGross(currGross);
        vo.setGrossDelta(PayrollAttributionCalculator.scale2(currGross.subtract(prevGross)));
        vo.setPrevTax(prevTax);
        vo.setCurrTax(currTax);
        vo.setTaxDelta(PayrollAttributionCalculator.scale2(currTax.subtract(prevTax)));
        vo.setPrevNet(prevNet);
        vo.setCurrNet(currNet);
        vo.setNetDelta(netDelta);
        vo.setNetDeltaPct(PayrollAttributionCalculator.scale2(item.getNetDeltaPct()));

        List<PayrollAttributionLineVO> attributions = deserializeAttributions(item.getAttributionJson());
        BigDecimal attrSum = PayrollAttributionCalculator.sumNetImpacts(attributions);
        vo.setAttributions(attributions);
        vo.setAttributionSum(attrSum);
        vo.setBalanced(attrSum.compareTo(netDelta) == 0);
        vo.setConfirmed(Integer.valueOf(1).equals(item.getConfirmedFlag()));
        vo.setConfirmRemark(item.getConfirmRemark());
        vo.setConfirmedBy(item.getConfirmedBy());
        vo.setConfirmedTime(item.getConfirmedTime());
        return vo;
    }

    private PayrollVarianceAuditVO filterAuditVO(PayrollVarianceAuditVO source,
                                                 String severityFilter,
                                                 Boolean unconfirmedOnly) {
        String normalizedSeverity = normalizeSeverityFilter(severityFilter);
        boolean onlyUnconfirmed = Boolean.TRUE.equals(unconfirmedOnly);
        if (normalizedSeverity == null && !onlyUnconfirmed) {
            return source;
        }
        List<PayrollVarianceItemVO> filtered = new ArrayList<>();
        for (PayrollVarianceItemVO item : safeList(source.getItems())) {
            if (normalizedSeverity != null && !normalizedSeverity.equals(item.getSeverity())) {
                continue;
            }
            if (onlyUnconfirmed && (!SEVERITY_WARNING.equals(item.getSeverity()) || Boolean.TRUE.equals(item.getConfirmed()))) {
                continue;
            }
            filtered.add(item);
        }
        source.setItems(filtered);
        return source;
    }

    private String serializeAttributions(List<PayrollAttributionLineVO> attributions) {
        try {
            return objectMapper.writeValueAsString(attributions);
        } catch (JsonProcessingException failure) {
            throw new HrBusinessException("PAYROLL_ATTRIBUTION_SERIALIZE_ERROR", "差异归因明细序列化失败", failure);
        }
    }

    private List<PayrollAttributionLineVO> deserializeAttributions(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<PayrollAttributionLineVO>>() {});
        } catch (JsonProcessingException failure) {
            log.warn("差异归因 JSON 反序列化失败，返回空列表 message={}", failure.getMessage());
            return Collections.emptyList();
        }
    }

    private static String resolveAuditStatus(int blockerCount, int warningCount, int confirmedWarningCount) {
        if (blockerCount > 0) {
            return STATUS_BLOCKED;
        }
        if (confirmedWarningCount < warningCount) {
            return STATUS_PENDING_CONFIRM;
        }
        return STATUS_PASSED;
    }

    private static BigDecimal resolveThreshold(BigDecimal custom,
                                               BigDecimal existing,
                                               BigDecimal fallback,
                                               String label) {
        BigDecimal candidate = custom != null ? custom : (existing != null ? existing : fallback);
        if (candidate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new HrBusinessException("INVALID_AUDIT_THRESHOLD", label + "必须大于 0");
        }
        return PayrollAttributionCalculator.scale2(candidate);
    }

    private static BigDecimal resolveSlipTax(HrSalarySlip slip) {
        if (slip == null) {
            return ZERO;
        }
        BigDecimal tax = PayrollAttributionCalculator.scale2(slip.getTaxAmount());
        if (tax.compareTo(BigDecimal.ZERO) != 0) {
            return tax;
        }
        return PayrollAttributionCalculator.scale2(slip.getCurrentTax());
    }

    private static BigDecimal calcDeltaPct(BigDecimal delta, BigDecimal base) {
        BigDecimal d = PayrollAttributionCalculator.scale2(delta);
        BigDecimal b = PayrollAttributionCalculator.scale2(base);
        if (b.compareTo(BigDecimal.ZERO) == 0) {
            if (d.compareTo(BigDecimal.ZERO) == 0) {
                return ZERO;
            }
            return d.signum() > 0 ? HUNDRED : HUNDRED.negate();
        }
        return d.multiply(HUNDRED).divide(b.abs(), 2, RoundingMode.HALF_UP);
    }

    private static String buildWarningReason(BigDecimal netDelta,
                                             BigDecimal netDeltaPct,
                                             BigDecimal grossDelta,
                                             BigDecimal grossDeltaPct,
                                             BigDecimal warnPct,
                                             BigDecimal warnAbs) {
        String direction = netDelta.signum() >= 0 ? "上涨" : "下降";
        return String.format(
                "实发环比%s %s%%（%s元），应发变动 %s元（%s%%），触发阈值 ±%s%% / ¥%s",
                direction,
                netDeltaPct.abs().toPlainString(),
                formatSigned(netDelta),
                formatSigned(grossDelta),
                formatSigned(grossDeltaPct),
                warnPct.toPlainString(),
                warnAbs.toPlainString()
        );
    }

    private static String resolveCurrentPeriodMonth(List<HrSalarySlip> currSlips, HrPayrollPeriod period) {
        for (HrSalarySlip slip : currSlips) {
            if (slip != null && StringUtils.hasText(slip.getPeriodMonth())) {
                return slip.getPeriodMonth().trim();
            }
        }
        if (period != null && period.getEndDate() != null) {
            return YearMonth.from(period.getEndDate()).toString();
        }
        return null;
    }

    private static String resolveEmployeeName(Long employeeId,
                                              List<HrPayrollBatchEmployee> empBatchRows,
                                              HrEmployee empInfo) {
        for (HrPayrollBatchEmployee row : empBatchRows) {
            if (row != null && StringUtils.hasText(row.getEmployeeName())) {
                return row.getEmployeeName().trim();
            }
        }
        if (empInfo != null && StringUtils.hasText(empInfo.getName())) {
            return empInfo.getName().trim();
        }
        return "员工#" + employeeId;
    }

    private static String resolveDeptName(HrEmployee empInfo, Map<Long, String> deptNameMap) {
        if (empInfo == null || empInfo.getDeptId() == null) {
            return "";
        }
        String name = deptNameMap.get(empInfo.getDeptId());
        return name == null ? "" : name;
    }

    private static String extractSkippedMessage(List<HrPayrollBatchEmployee> empBatchRows) {
        for (HrPayrollBatchEmployee row : empBatchRows) {
            if (row != null && "SKIPPED".equals(row.getCalcStatus()) && StringUtils.hasText(row.getErrorMessage())) {
                return row.getErrorMessage().trim();
            }
        }
        return null;
    }

    private static String requireValidRemark(String remark) {
        if (!StringUtils.hasText(remark)) {
            throw new HrBusinessException("CONFIRM_REMARK_REQUIRED", "请填写核实确认说明");
        }
        String trimmed = remark.trim();
        if (trimmed.length() > MAX_REASON_LENGTH) {
            throw new HrBusinessException("CONFIRM_REMARK_TOO_LONG", "核实确认说明不能超过500个字符");
        }
        return trimmed;
    }

    private static String normalizeSeverityFilter(String severity) {
        if (!StringUtils.hasText(severity)) {
            return null;
        }
        String upper = severity.trim().toUpperCase();
        if ("ALL".equals(upper)) {
            return null;
        }
        if (!List.of(SEVERITY_BLOCKER, SEVERITY_WARNING, SEVERITY_INFO).contains(upper)) {
            throw new HrBusinessException("INVALID_SEVERITY_FILTER", "不支持的风险等级筛选：" + severity);
        }
        return upper;
    }

    private static Comparator<HrPayrollVarianceItem> itemComparator() {
        return Comparator
                .comparingInt((HrPayrollVarianceItem row) -> severityRank(row.getSeverity()))
                .thenComparingInt(row -> Integer.valueOf(1).equals(row.getConfirmedFlag()) ? 1 : 0)
                .thenComparing((HrPayrollVarianceItem a, HrPayrollVarianceItem b) -> {
                    BigDecimal absA = PayrollAttributionCalculator.scale2(a.getNetDelta()).abs();
                    BigDecimal absB = PayrollAttributionCalculator.scale2(b.getNetDelta()).abs();
                    return absB.compareTo(absA);
                })
                .thenComparing(HrPayrollVarianceItem::getEmployeeId, Comparator.nullsLast(Long::compareTo));
    }

    private static int severityRank(String severity) {
        if (SEVERITY_BLOCKER.equals(severity)) {
            return 0;
        }
        if (SEVERITY_WARNING.equals(severity)) {
            return 1;
        }
        return 2;
    }

    private static String formatSigned(BigDecimal value) {
        BigDecimal scaled = PayrollAttributionCalculator.scale2(value);
        return scaled.signum() > 0 ? "+" + scaled.toPlainString() : scaled.toPlainString();
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen);
    }

    private static int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private static <T> List<T> safeList(List<T> rows) {
        return rows == null ? Collections.emptyList() : rows;
    }
}
