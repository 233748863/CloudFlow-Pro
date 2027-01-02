package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.client.HrAuthReferenceClient;
import com.cloudflow.hr.client.dto.HrRemoteModels;
import com.cloudflow.hr.config.HrSalaryJsonTypeHandler;
import com.cloudflow.hr.domain.dto.HrBankCardPayload;
import com.cloudflow.hr.domain.dto.HrFamilyMemberPayload;
import com.cloudflow.hr.domain.dto.ess.HrEssCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrBankCard;
import com.cloudflow.hr.domain.entity.HrBenefitPayment;
import com.cloudflow.hr.domain.entity.HrBenefitScheme;
import com.cloudflow.hr.domain.entity.HrCertificateRequest;
import com.cloudflow.hr.domain.entity.HrCompComponent;
import com.cloudflow.hr.domain.entity.HrContractSignature;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrEmployeeBenefit;
import com.cloudflow.hr.domain.entity.HrEmployeeComp;
import com.cloudflow.hr.domain.entity.HrEmployeeContract;
import com.cloudflow.hr.domain.entity.HrFamilyMember;
import com.cloudflow.hr.domain.entity.HrLeavePeriod;
import com.cloudflow.hr.domain.entity.HrLeaveQuota;
import com.cloudflow.hr.domain.entity.HrLeaveType;
import com.cloudflow.hr.domain.entity.HrPayrollPeriod;
import com.cloudflow.hr.domain.entity.HrPointAccount;
import com.cloudflow.hr.domain.entity.HrSalarySlip;
import com.cloudflow.hr.domain.vo.HrEmployeeSummaryVO;
import com.cloudflow.hr.domain.vo.ess.HrBankCardVO;
import com.cloudflow.hr.domain.vo.ess.HrBenefitPaymentVO;
import com.cloudflow.hr.domain.vo.ess.HrCertificateRequestVO;
import com.cloudflow.hr.domain.vo.ess.HrContractSignatureVO;
import com.cloudflow.hr.domain.vo.ess.HrEmployeeContractVO;
import com.cloudflow.hr.domain.vo.ess.HrEssEmployeeBlockVO;
import com.cloudflow.hr.domain.vo.ess.HrEssLeaveBalanceVO;
import com.cloudflow.hr.domain.vo.ess.HrEssOverviewVO;
import com.cloudflow.hr.domain.vo.ess.HrEssPendingContractVO;
import com.cloudflow.hr.domain.vo.ess.HrEssPortalSummaryVO;
import com.cloudflow.hr.domain.vo.ess.HrEssUnreadMessageVO;
import com.cloudflow.hr.domain.vo.ess.HrFamilyMemberVO;
import com.cloudflow.hr.domain.vo.ess.HrSalarySlipVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrBankCardMapper;
import com.cloudflow.hr.mapper.HrBenefitPaymentMapper;
import com.cloudflow.hr.mapper.HrBenefitSchemeMapper;
import com.cloudflow.hr.mapper.HrCertificateRequestMapper;
import com.cloudflow.hr.mapper.HrCompComponentMapper;
import com.cloudflow.hr.mapper.HrContractSignatureMapper;
import com.cloudflow.hr.mapper.HrEmployeeBenefitMapper;
import com.cloudflow.hr.mapper.HrEmployeeCompMapper;
import com.cloudflow.hr.mapper.HrEmployeeContractMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrFamilyMemberMapper;
import com.cloudflow.hr.mapper.HrGrievanceMapper;
import com.cloudflow.hr.mapper.HrLeavePeriodMapper;
import com.cloudflow.hr.mapper.HrLeaveQuotaMapper;
import com.cloudflow.hr.mapper.HrLeaveTypeMapper;
import com.cloudflow.hr.mapper.HrPayrollPeriodMapper;
import com.cloudflow.hr.mapper.HrPointAccountMapper;
import com.cloudflow.hr.mapper.HrSalarySlipMapper;
import com.cloudflow.hr.service.HrAdvancePayrollService;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrEssSupport;
import com.cloudflow.hr.service.HrPayrollCalculationService;
import com.cloudflow.hr.service.HrPayrollComponentSnapshot;
import com.cloudflow.hr.service.HrPayrollConfigurationService;
import com.cloudflow.hr.service.HrRuleSupport;
import com.cloudflow.hr.service.HrSocialSecurityCalculator;
import com.cloudflow.hr.service.IHrEssService;
import com.cloudflow.hr.service.IHrIntegrationQueryService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrEssServiceImpl implements IHrEssService {

    private static final BigDecimal DEFAULT_PERSONAL_RATE = new BigDecimal("0.105");
    private static final BigDecimal DEFAULT_COMPANY_RATE = new BigDecimal("0.245");
    private static final Pattern PERIOD_MONTH_PATTERN = Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");
    private static final Set<String> PUBLISHED_SLIP_STATUSES = Set.of("SUBMITTED", "PAID", "CONFIRMED");

    private final HrEssSupport essSupport;
    private final HrDomainGuardService guardService;
    private final IHrIntegrationQueryService integrationQueryService;
    private final HrSalarySlipMapper salarySlipMapper;
    private final HrEmployeeMapper employeeMapper;
    private final HrEmployeeCompMapper employeeCompMapper;
    private final HrCompComponentMapper compComponentMapper;
    private final HrEmployeeBenefitMapper employeeBenefitMapper;
    private final HrBenefitSchemeMapper benefitSchemeMapper;
    private final HrBenefitPaymentMapper benefitPaymentMapper;
    private final HrBankCardMapper bankCardMapper;
    private final HrFamilyMemberMapper familyMemberMapper;
    private final HrLeaveQuotaMapper leaveQuotaMapper;
    private final HrLeavePeriodMapper leavePeriodMapper;
    private final HrLeaveTypeMapper leaveTypeMapper;
    private final HrEmployeeContractMapper employeeContractMapper;
    private final HrContractSignatureMapper contractSignatureMapper;
    private final HrCertificateRequestMapper certificateRequestMapper;
    private final HrAuthReferenceClient authReferenceClient;
    private final HrPointAccountMapper pointAccountMapper;
    private final HrGrievanceMapper grievanceMapper;
    private final ObjectMapper objectMapper;
    private final HrRuleSupport ruleSupport;
    private final HrPayrollCalculationService payrollCalculation;
    private final HrPayrollConfigurationService payrollConfiguration;
    private final HrPayrollPeriodMapper payrollPeriodMapper;
    private final HrAdvancePayrollService advancePayroll;

    @Override
    public int generateSalarySlips(String periodMonth, Long employeeId) {
        validatePeriodMonth(periodMonth);
        Long tenantId = currentTenantId();

        if (employeeId != null) {
            ruleSupport.assertEmployeeScope(employeeId);
        }
        Set<Long> allowedEmployees = ruleSupport.employees(employeeId == null ? null : List.of(employeeId), null)
                .stream()
                .map(HrEmployee::getId)
                .collect(Collectors.toSet());
        List<HrEmployeeComp> comps = employeeCompMapper
                .selectEmployeeCompList(tenantId, employeeId, null, null, "ACTIVE")
                .stream()
                .filter(comp -> allowedEmployees.contains(comp.getEmployeeId()))
                .toList();
        if (comps.isEmpty()) {
            return 0;
        }

        YearMonth month = YearMonth.parse(periodMonth);
        List<HrPayrollPeriod> periods = payrollPeriodMapper.selectOverlapping(
                tenantId, month.atDay(1), month.atEndOfMonth());
        HrPayrollPeriod period = new HrPayrollPeriod();
        period.setStartDate(month.atDay(1));
        period.setEndDate(month.atEndOfMonth());
        period.setStatus("OPEN");
        period.setFrequency("MONTHLY");
        if (!periods.isEmpty()) {
            if (periods.size() != 1
                    || !periods.get(0).getStartDate().equals(period.getStartDate())
                    || !periods.get(0).getEndDate().equals(period.getEndDate())) {
                throw new HrBusinessException("PAYROLL_PERIOD_MANAGED", "该月已划分薪资周期，请通过对应批次计算");
            }
            period = periods.get(0);
        }
        HrPayrollPeriod selectedPeriod = period;
        int created = 0;
        for (Long selectedEmployee : comps.stream().map(HrEmployeeComp::getEmployeeId).distinct().toList()) {
            ruleSupport.assertEmployeeScope(selectedEmployee);
            created += payrollCalculation.withGenerationLocks(selectedEmployee, selectedPeriod, () -> {
                HrPayrollPeriod activePeriod = selectedPeriod.getPeriodId() == null
                        ? selectedPeriod
                        : payrollConfiguration.period(selectedPeriod.getPeriodId());
                payrollConfiguration.assertOpen(activePeriod);
                if (salarySlipMapper.countByEmployeeAndMonth(tenantId, selectedEmployee, periodMonth) > 0) {
                    return 0;
                }
                String error = payrollCalculation.preCheck(selectedEmployee, selectedPeriod, false);
                if (error != null) {
                    throw new HrBusinessException("PAYROLL_PRECHECK_FAILED", error);
                }
                payrollCalculation.assertNoOverlappingSlip(selectedEmployee, selectedPeriod, null);
                HrSalarySlip slip = previewSalarySlip(selectedEmployee, selectedPeriod, false);
                salarySlipMapper.insert(slip);
                slip = advancePayroll.reserveCalculated(slip.getId());
                slip.setStatus("SUBMITTED");
                sealSalarySlip(slip);
                if (salarySlipMapper.updateById(slip) != 1) {
                    throw new HrBusinessException("SALARY_SLIP_CHANGED", "工资单已变化，请重新读取");
                }
                ruleSupport.audit("SALARY_SLIP", slip.getId(), "GENERATE", Map.of("periodMonth", periodMonth));
                return 1;
            });
        }
        log.info("月度工资条生成完成，periodMonth: {}, tenant: {}, employees: {}, created: {}",
                periodMonth, tenantId, comps.size(), created);
        return created;
    }

    @Override
    public Long generateSalarySlipForBatch(Long employeeId, HrPayrollPeriod period, Long batchId, boolean deductUnverified) {
        return payrollCalculation.withGenerationLocks(employeeId, period, () -> {
            payrollConfiguration.assertOpen(payrollConfiguration.period(period.getPeriodId()));
            payrollCalculation.assertNoOverlappingSlip(employeeId, period, batchId);
            List<HrSalarySlip> existing = salarySlipMapper.selectActiveByBatchAndEmployee(
                    currentTenantId(), employeeId, batchId);
            if (!existing.isEmpty()) {
                HrSalarySlip old = existing.get(0);
                if (!"DRAFT".equals(old.getStatus()) || Boolean.TRUE.equals(old.getEmployeeConfirmed())) {
                    throw new HrBusinessException("SALARY_SLIP_FINAL", "已确定工资单只能补正");
                }
            }
            HrSalarySlip slip = previewSalarySlip(employeeId, period, deductUnverified);
            slip.setBatchId(batchId);
            slip.setDigestSha256(null);
            if (existing.isEmpty()) {
                salarySlipMapper.insert(slip);
            } else {
                slip.setId(existing.get(0).getId());
                slip.setVersion(existing.get(0).getVersion());
                salarySlipMapper.updateById(slip);
            }
            return advancePayroll.reserveCalculated(slip.getId()).getId();
        });
    }

    @Override
    public HrSalarySlip previewSalarySlip(Long employeeId, HrPayrollPeriod period, boolean deductUnverified) {
        ruleSupport.assertEmployeeScope(employeeId);
        HrEmployeeComp comp = payrollCalculation.compensation(employeeId, period.getEndDate());
        HrSalarySlip slip = composeSlip(currentTenantId(), comp, period);
        payrollCalculation.apply(slip, period, deductUnverified);
        slip.setPayDate(period.getPayDate() == null ? period.getEndDate() : period.getPayDate());
        LocalDateTime now = LocalDateTime.now();
        slip.setCreateTime(now);
        slip.setUpdateTime(now);
        slip.setVersion(0);
        return slip;
    }

    @Override
    public void sealSalarySlip(HrSalarySlip slip) {
        slip.setDigestSha256(computeDigest(slip));
    }

    @Override
    public void verifySalarySlip(HrSalarySlip slip) {
        assertDigestValid(slip);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmSalarySlip(Long slipId) {
        if (slipId == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "工资条 ID 不能为空");
        }
        HrSalarySlip slip = salarySlipMapper.selectById(slipId);
        if (slip == null || !Objects.equals(slip.getTenantId(), currentTenantId())
                || !Integer.valueOf(0).equals(slip.getDeleted())) {
            throw new HrBusinessException("SLIP_NOT_FOUND", "工资条不存在：" + slipId);
        }
        essSupport.assertOwner(slip.getEmployeeId());
        if (!PUBLISHED_SLIP_STATUSES.contains(String.valueOf(slip.getStatus()))) {
            throw new HrBusinessException("SALARY_SLIP_NOT_PUBLISHED", "工资单尚未确定，暂不能确认");
        }
        assertDigestValid(slip);
        LocalDateTime now = LocalDateTime.now();
        salarySlipMapper.confirmSlip(currentTenantId(), slipId, now, now);
        ruleSupport.audit("SALARY_SLIP", slipId, "EMPLOYEE_CONFIRM", Map.of());
    }

    @Override
    public PageResult<HrSalarySlip> pageMySalarySlips(PageQuery pageQuery, String periodMonth, String status) {
        Long employeeId = essSupport.currentEmployeeId();
        Page<HrSalarySlip> page = salarySlipMapper.selectMySlipPage(
                pageQuery.build(),
                currentTenantId(),
                employeeId,
                StringUtils.hasText(periodMonth) ? periodMonth.trim() : null,
                StringUtils.hasText(status) ? status.trim() : null);
        page.getRecords().forEach(this::assertDigestValid);
        ruleSupport.audit("SALARY_SLIP", null, "READ_MINE", Map.of("employeeId", employeeId));
        return PageResult.build(page);
    }

    @Override
    public PageResult<HrSalarySlipVO> pageMySalarySlipVOs(HrEssCommonQueryDTO query) {
        HrEssCommonQueryDTO effective = query == null ? new HrEssCommonQueryDTO() : query;
        PageResult<HrSalarySlip> raw = pageMySalarySlips(effective, effective.getPeriodMonth(), effective.getStatus());
        PageResult<HrSalarySlipVO> result = new PageResult<>();
        result.setItems(raw.getItems().stream().map(this::toSalarySlipVO).toList());
        result.setTotal(raw.getTotal());
        result.setPageNum(raw.getPageNum());
        result.setPageSize(raw.getPageSize());
        return result;
    }

    @Override
    public HrSalarySlip getMySalarySlip(Long slipId) {
        if (slipId == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "工资条 ID 不能为空");
        }
        HrSalarySlip slip = salarySlipMapper.selectById(slipId);
        if (slip == null || !Objects.equals(slip.getDeleted(), 0)
                || !Objects.equals(slip.getTenantId(), currentTenantId())
                || !PUBLISHED_SLIP_STATUSES.contains(String.valueOf(slip.getStatus()))) {
            throw new HrBusinessException("SLIP_NOT_FOUND", "工资条不存在：" + slipId);
        }
        essSupport.assertOwner(slip.getEmployeeId());
        assertDigestValid(slip);
        ruleSupport.audit("SALARY_SLIP", slipId, "READ_MINE", Map.of());
        return slip;
    }

    @Override
    public HrSalarySlipVO getMySalarySlipVO(Long slipId) {
        return toSalarySlipVO(getMySalarySlip(slipId));
    }

    @Override
    public com.cloudflow.common.core.printing.PrintData getMySalarySlipPrintData(Long slipId) {
        HrSalarySlip slip = getMySalarySlip(slipId);
        Set<String> displayTypes = Set.of("EARNING", "DEDUCTION");
        Set<String> displayFields = Set.of("type", "name", "salaryComponentName", "amount");
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("id", slip.getId());
        values.put("employeeId", slip.getEmployeeId());
        values.put("batchId", slip.getBatchId());
        values.put("periodMonth", slip.getPeriodMonth());
        values.put("grossTotal", slip.getGrossTotal());
        values.put("deductionTotal", slip.getDeductionTotal());
        values.put("netTotal", slip.getNetTotal());
        values.put("taxAmount", slip.getTaxAmount());
        values.put("benefitAmount", slip.getBenefitAmount());
        values.put("payDate", slip.getPayDate());
        values.put("status", slip.getStatus());
        values.put("employeeConfirmed", slip.getEmployeeConfirmed());
        values.put("confirmedTime", slip.getConfirmedTime());

        List<Map<String, Object>> components = new ArrayList<>();
        if (slip.getComponents() != null) {
            for (Map<String, Object> item : slip.getComponents()) {
                if (!displayTypes.contains(String.valueOf(item.get("type")))) {
                    continue;
                }
                Map<String, Object> display = new LinkedHashMap<>(item);
                display.keySet().retainAll(displayFields);
                components.add(display);
            }
        }
        values.put("components", components);
        return new com.cloudflow.common.core.printing.PrintData(
                UserContext.getTenantId(), "SALARY_SLIP", slipId.toString(), null, null, values);
    }

    @Override
    public List<HrSalarySlip> listMySlips(int limit) {
        Long employeeId = essSupport.currentEmployeeId();
        int safeLimit = Math.max(1, Math.min(limit, 36));
        List<HrSalarySlip> rows = salarySlipMapper.selectMyPublishedSlips(currentTenantId(), employeeId, safeLimit);
        rows.forEach(this::assertDigestValid);
        ruleSupport.audit("SALARY_SLIP", null, "EMPLOYEE_READ_LIST",
                Map.of("employeeId", employeeId, "count", rows.size()));
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int generateBenefitPayments(String periodMonth, Long employeeId) {
        validatePeriodMonth(periodMonth);
        Long tenantId = currentTenantId();
        List<HrEmployeeBenefit> enrollments = employeeBenefitMapper
                .selectEmployeeBenefitList(tenantId, employeeId, "ACTIVE");
        if (enrollments.isEmpty()) {
            return 0;
        }
        Map<Long, HrBenefitScheme> schemes = loadSchemes(tenantId);
        int created = 0;
        for (HrEmployeeBenefit enrollment : enrollments) {
            if (benefitPaymentMapper.countByEmployeeSchemeMonth(
                    tenantId, enrollment.getEmployeeId(), enrollment.getSchemeId(), periodMonth) > 0) {
                continue;
            }
            HrBenefitScheme scheme = schemes.get(enrollment.getSchemeId());
            HrBenefitPayment payment = composeBenefitPayment(tenantId, enrollment, scheme, periodMonth);
            benefitPaymentMapper.insert(payment);
            created++;
        }
        log.info("月度福利明细生成完成，periodMonth: {}, tenant: {}, enrollments: {}, created: {}",
                periodMonth, tenantId, enrollments.size(), created);
        return created;
    }

    @Override
    public List<HrBenefitPaymentVO> listBenefitPayments(HrEssCommonQueryDTO query) {
        Long tenantId = currentTenantId();
        Long targetEmployeeId = query != null && query.getEmployeeId() != null && guardService.isPrivilegedUser()
                ? query.getEmployeeId()
                : essSupport.currentEmployeeId();
        if (targetEmployeeId != null && !guardService.isPrivilegedUser()) {
            essSupport.assertOwner(targetEmployeeId);
        }
        String periodMonth = query != null && StringUtils.hasText(query.getPeriodMonth())
                ? query.getPeriodMonth().trim() : null;
        String status = query != null && StringUtils.hasText(query.getStatus())
                ? query.getStatus().trim() : null;
        return benefitPaymentMapper.selectListByCondition(tenantId, targetEmployeeId, periodMonth, status)
                .stream()
                .map(this::toBenefitPaymentVO)
                .toList();
    }

    @Override
    public List<HrBankCardVO> listMyBankCards() {
        Long employeeId = essSupport.currentEmployeeId();
        return bankCardMapper.selectByEmployee(currentTenantId(), employeeId).stream()
                .map(this::toBankCardVO)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createBankCard(HrBankCardPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "银行卡信息不能为空");
        }
        if (!StringUtils.hasText(payload.getBankName()) || !StringUtils.hasText(payload.getAccountNo())) {
            throw new HrBusinessException("INVALID_PARAMETER", "开户银行与银行卡号不能为空");
        }
        Long employeeId = essSupport.currentEmployeeId();
        Long tenantId = currentTenantId();
        LocalDateTime now = LocalDateTime.now();

        HrBankCard entity = new HrBankCard();
        entity.setTenantId(tenantId);
        entity.setEmployeeId(employeeId);
        entity.setBankName(payload.getBankName().trim());
        entity.setBankBranch(payload.getBankBranch());
        entity.setAccountNo(payload.getAccountNo().trim());
        entity.setAccountHolder(StringUtils.hasText(payload.getAccountHolder())
                ? payload.getAccountHolder().trim() : currentUserName());
        boolean primary = Boolean.TRUE.equals(payload.getIsPrimary());
        entity.setIsPrimary(primary);
        entity.setStatus(StringUtils.hasText(payload.getStatus()) ? payload.getStatus().trim() : "ACTIVE");
        entity.setDeleted(0);
        entity.setVersion(0);
        entity.setCreateBy(currentUserName());
        entity.setUpdateBy(currentUserName());
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        bankCardMapper.insert(entity);
        if (primary) {
            bankCardMapper.resetOtherPrimary(tenantId, employeeId, entity.getId(), now);
        }
        guardService.writeAuditLog("hr_bank_card", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新银行卡", highRisk = true)
    public void updateBankCard(Long id, HrBankCardPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "银行卡信息不能为空");
        }
        HrBankCard existing = loadBankCard(id);
        essSupport.assertOwner(existing.getEmployeeId());
        HrBankCard before = copyBankCard(existing);
        LocalDateTime now = LocalDateTime.now();

        if (StringUtils.hasText(payload.getBankName())) {
            existing.setBankName(payload.getBankName().trim());
        }
        if (payload.getBankBranch() != null) {
            existing.setBankBranch(payload.getBankBranch());
        }
        if (StringUtils.hasText(payload.getAccountNo())) {
            existing.setAccountNo(payload.getAccountNo().trim());
        }
        if (StringUtils.hasText(payload.getAccountHolder())) {
            existing.setAccountHolder(payload.getAccountHolder().trim());
        }
        if (payload.getIsPrimary() != null) {
            existing.setIsPrimary(payload.getIsPrimary());
        }
        if (StringUtils.hasText(payload.getStatus())) {
            existing.setStatus(payload.getStatus().trim());
        }
        existing.setUpdateBy(currentUserName());
        existing.setUpdateTime(now);
        bankCardMapper.updateById(existing);
        if (Boolean.TRUE.equals(payload.getIsPrimary())) {
            bankCardMapper.resetOtherPrimary(currentTenantId(), existing.getEmployeeId(), id, now);
        }
        guardService.writeAuditLog("hr_bank_card", id, "UPDATE", before, existing);
    }

    @Override
    @Audit(name = "删除银行卡", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteBankCard(Long id) {
        HrBankCard existing = loadBankCard(id);
        essSupport.assertOwner(existing.getEmployeeId());
        bankCardMapper.softDeleteById(currentTenantId(), id, currentUserName(), LocalDateTime.now());
        guardService.writeAuditLog("hr_bank_card", id, "DELETE", existing, null);
    }

    @Override
    public List<HrFamilyMemberVO> listMyFamilyMembers() {
        Long employeeId = essSupport.currentEmployeeId();
        return familyMemberMapper.selectByEmployee(currentTenantId(), employeeId).stream()
                .map(this::toFamilyMemberVO)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createFamilyMember(HrFamilyMemberPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "家庭成员信息不能为空");
        }
        if (!StringUtils.hasText(payload.getMemberName()) || !StringUtils.hasText(payload.getRelationship())) {
            throw new HrBusinessException("INVALID_PARAMETER", "成员姓名与关系不能为空");
        }
        Long employeeId = essSupport.currentEmployeeId();
        LocalDateTime now = LocalDateTime.now();

        HrFamilyMember entity = new HrFamilyMember();
        entity.setTenantId(currentTenantId());
        entity.setEmployeeId(employeeId);
        entity.setMemberName(payload.getMemberName().trim());
        entity.setRelationship(payload.getRelationship().trim());
        entity.setIdCardNo(payload.getIdCardNo());
        entity.setBirthDate(payload.getBirthDate());
        entity.setOccupation(payload.getOccupation());
        entity.setPhone(payload.getPhone());
        entity.setIsDependent(Boolean.TRUE.equals(payload.getIsDependent()));
        entity.setRemark(payload.getRemark());
        entity.setDeleted(0);
        entity.setCreateBy(currentUserName());
        entity.setUpdateBy(currentUserName());
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        familyMemberMapper.insert(entity);
        guardService.writeAuditLog("hr_family_member", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateFamilyMember(Long id, HrFamilyMemberPayload payload) {
        if (payload == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "家庭成员信息不能为空");
        }
        HrFamilyMember existing = loadFamilyMember(id);
        essSupport.assertOwner(existing.getEmployeeId());
        HrFamilyMember before = copyFamilyMember(existing);

        if (StringUtils.hasText(payload.getMemberName())) {
            existing.setMemberName(payload.getMemberName().trim());
        }
        if (StringUtils.hasText(payload.getRelationship())) {
            existing.setRelationship(payload.getRelationship().trim());
        }
        if (payload.getIdCardNo() != null) {
            existing.setIdCardNo(payload.getIdCardNo());
        }
        if (payload.getBirthDate() != null) {
            existing.setBirthDate(payload.getBirthDate());
        }
        if (payload.getOccupation() != null) {
            existing.setOccupation(payload.getOccupation());
        }
        if (payload.getPhone() != null) {
            existing.setPhone(payload.getPhone());
        }
        if (payload.getIsDependent() != null) {
            existing.setIsDependent(payload.getIsDependent());
        }
        if (payload.getRemark() != null) {
            existing.setRemark(payload.getRemark());
        }
        existing.setUpdateBy(currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        familyMemberMapper.updateById(existing);
        guardService.writeAuditLog("hr_family_member", id, "UPDATE", before, existing);
    }

    @Override
    @Audit(name = "删除家庭成员", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteFamilyMember(Long id) {
        HrFamilyMember existing = loadFamilyMember(id);
        essSupport.assertOwner(existing.getEmployeeId());
        familyMemberMapper.softDeleteById(currentTenantId(), id, currentUserName(), LocalDateTime.now());
        guardService.writeAuditLog("hr_family_member", id, "DELETE", existing, null);
    }

    @Override
    public PageResult<HrCertificateRequestVO> pageMyCertificates(HrEssCommonQueryDTO query) {
        HrEssCommonQueryDTO effective = query == null ? new HrEssCommonQueryDTO() : query;
        Long employeeId = essSupport.currentEmployeeId();
        Page<HrCertificateRequest> page = certificateRequestMapper.selectMyPage(
                effective.build(),
                currentTenantId(),
                employeeId,
                StringUtils.hasText(effective.getStatus()) ? effective.getStatus().trim() : null,
                StringUtils.hasText(effective.getCertificateType()) ? effective.getCertificateType().trim() : null);
        PageResult<HrCertificateRequestVO> result = new PageResult<>();
        result.setItems(page.getRecords().stream().map(this::toCertificateVO).toList());
        result.setTotal(page.getTotal());
        result.setPageNum((int) page.getCurrent());
        result.setPageSize((int) page.getSize());
        return result;
    }

    @Override
    public HrCertificateRequestVO getMyCertificate(Long id) {
        if (id == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "证明申请 ID 不能为空");
        }
        HrCertificateRequest request = certificateRequestMapper.selectById(id);
        if (request == null || !Objects.equals(request.getTenantId(), currentTenantId())
                || !Integer.valueOf(0).equals(request.getDeleted())) {
            throw new HrBusinessException("CERTIFICATE_NOT_FOUND", "证明申请不存在");
        }
        essSupport.assertOwner(request.getEmployeeId());
        return toCertificateVO(request);
    }

    @Override
    public List<HrEmployeeContractVO> listMyContracts() {
        Long employeeId = essSupport.currentEmployeeId();
        return employeeContractMapper.selectByEmployee(currentTenantId(), employeeId).stream()
                .map(this::toContractVO)
                .toList();
    }

    @Override
    public List<HrContractSignatureVO> listMyContractSignatures() {
        Long employeeId = essSupport.currentEmployeeId();
        return contractSignatureMapper.selectBySigner(currentTenantId(), employeeId).stream()
                .map(this::toSignatureVO)
                .toList();
    }

    @Override
    public HrEssPortalSummaryVO portalSummary() {
        Long employeeId = essSupport.currentEmployeeId();
        Long tenantId = currentTenantId();
        UnreadMessageBundle unread = loadUnreadMessages(tenantId, employeeId);

        HrEssPortalSummaryVO summary = new HrEssPortalSummaryVO();
        summary.setEmployee(buildEmployeeBlock(employeeId));
        summary.setLeaveBalances(buildLeaveBalances(tenantId, employeeId));
        summary.setLatestSlip(buildLatestSlipVO(tenantId, employeeId));
        summary.setPendingContracts(buildPendingContracts(tenantId, employeeId));
        summary.setRecentCertificates(certificateRequestMapper.selectRecentByEmployee(tenantId, employeeId, 5)
                .stream().map(this::toCertificateVO).toList());
        summary.setUnreadMessages(unread.items());
        summary.setUnreadCount(unread.total());
        return summary;
    }

    @Override
    public HrEssOverviewVO overview() {
        Long employeeId = essSupport.currentEmployeeId();
        Long tenantId = currentTenantId();
        UnreadMessageBundle unread = loadUnreadMessages(tenantId, employeeId);
        List<HrSalarySlip> recentSlips = salarySlipMapper.selectMyPublishedSlips(tenantId, employeeId, 6);
        recentSlips.forEach(this::assertDigestValid);
        if (!recentSlips.isEmpty()) {
            ruleSupport.audit("SALARY_SLIP", recentSlips.get(0).getId(), "EMPLOYEE_READ_PORTAL", Map.of());
        }
        List<HrSalarySlipVO> recentSlipVOs = recentSlips.stream().map(this::toSalarySlipVO).toList();
        HrPointAccount pointAccount = pointAccountMapper.selectByEmployee(tenantId, employeeId);
        int pointBalance = pointAccount != null && pointAccount.getAvailablePoints() != null
                ? pointAccount.getAvailablePoints() : 0;
        int activeGrievanceCount = (int) grievanceMapper.countActiveByEmployee(tenantId, employeeId);
        int bankCardCount = bankCardMapper.selectByEmployee(tenantId, employeeId).size();
        int familyMemberCount = familyMemberMapper.selectByEmployee(tenantId, employeeId).size();

        HrEssOverviewVO vo = new HrEssOverviewVO();
        vo.setEmployee(buildEmployeeBlock(employeeId));
        vo.setLeaveBalances(buildLeaveBalances(tenantId, employeeId));
        vo.setLatestSlip(recentSlipVOs.isEmpty() ? null : recentSlipVOs.get(0));
        vo.setRecentSlips(recentSlipVOs);
        vo.setPendingContracts(buildPendingContracts(tenantId, employeeId));
        vo.setRecentCertificates(certificateRequestMapper.selectRecentByEmployee(tenantId, employeeId, 5)
                .stream().map(this::toCertificateVO).toList());
        vo.setUnreadMessages(unread.items());
        vo.setUnreadCount(unread.total());
        vo.setPointBalance(pointBalance);
        vo.setActiveGrievanceCount(activeGrievanceCount);
        vo.setBankCardCount(bankCardCount);
        vo.setFamilyMemberCount(familyMemberCount);
        return vo;
    }

    private HrEssEmployeeBlockVO buildEmployeeBlock(Long employeeId) {
        HrEssEmployeeBlockVO block = new HrEssEmployeeBlockVO();
        block.setEmployeeId(employeeId);
        HrEmployee employee = employeeMapper.selectById(employeeId);
        if (employee != null) {
            block.setEmployeeNo(employee.getEmployeeNo());
            block.setName(employee.getName());
            block.setEmployeeStatus(employee.getEmployeeStatus());
            block.setHireDate(employee.getHireDate());
        }
        integrationQueryService.findEmployee(employeeId).ifPresent((HrEmployeeSummaryVO vo) -> {
            block.setDeptId(vo.getDeptId());
            block.setDeptName(vo.getDeptName());
            block.setPositionId(vo.getPositionId());
            block.setPositionName(vo.getPositionName());
        });
        return block;
    }

    private List<HrEssLeaveBalanceVO> buildLeaveBalances(Long tenantId, Long employeeId) {
        LocalDate today = LocalDate.now();
        List<HrLeavePeriod> periods = leavePeriodMapper.selectOpenForDate(tenantId, today);
        if (periods.isEmpty()) {
            return List.of();
        }
        if (periods.size() != 1) {
            throw new HrBusinessException("LEAVE_PERIOD_CONFLICT", "当前日期存在重叠的开放假期周期，请先核对周期配置");
        }
        HrLeavePeriod period = periods.get(0);
        List<HrLeaveQuota> quotas = leaveQuotaMapper.selectByEmployeeAndPeriod(tenantId, employeeId, period.getPeriodId());
        if (quotas.isEmpty()) {
            return List.of();
        }
        Map<Long, HrLeaveType> typeMap = new HashMap<>();
        for (HrLeaveType type : leaveTypeMapper.selectByTenant(tenantId)) {
            typeMap.put(type.getId(), type);
        }
        List<HrEssLeaveBalanceVO> result = new ArrayList<>();
        for (HrLeaveQuota quota : quotas) {
            HrLeaveType type = typeMap.get(quota.getLeaveTypeId());
            HrEssLeaveBalanceVO row = new HrEssLeaveBalanceVO();
            row.setLeaveTypeId(quota.getLeaveTypeId());
            row.setPeriodId(quota.getPeriodId());
            row.setLeaveCode(type == null ? null : type.getLeaveCode());
            row.setLeaveName(type == null ? null : type.getLeaveName());
            row.setUnit(type == null ? "DAY" : type.getUnit());
            row.setTotalQuota(quota.getTotalQuota());
            row.setUsedQuota(quota.getUsedQuota());
            row.setFrozenQuota(quota.getFrozenQuota());
            row.setAvailableQuota(quota.getAvailableQuota());
            row.setExpiryDate(quota.getExpiryDate());
            result.add(row);
        }
        return result;
    }

    private HrSalarySlipVO buildLatestSlipVO(Long tenantId, Long employeeId) {
        List<HrSalarySlip> rows = salarySlipMapper.selectMyPublishedSlips(tenantId, employeeId, 1);
        if (rows.isEmpty()) {
            return null;
        }
        HrSalarySlip slip = rows.get(0);
        assertDigestValid(slip);
        ruleSupport.audit("SALARY_SLIP", slip.getId(), "EMPLOYEE_READ_PORTAL", Map.of());
        return toSalarySlipVO(slip);
    }

    private List<HrEssPendingContractVO> buildPendingContracts(Long tenantId, Long employeeId) {
        List<HrEmployeeContract> contracts = employeeContractMapper.selectPendingByEmployee(tenantId, employeeId);
        if (contracts.isEmpty()) {
            return List.of();
        }
        List<Long> contractIds = contracts.stream().map(HrEmployeeContract::getId).toList();
        Map<Long, HrContractSignature> sigMap = new HashMap<>();
        for (HrContractSignature signature : contractSignatureMapper.selectByContractIds(tenantId, contractIds)) {
            sigMap.putIfAbsent(signature.getContractId(), signature);
        }
        List<HrEssPendingContractVO> result = new ArrayList<>();
        for (HrEmployeeContract contract : contracts) {
            HrEssPendingContractVO row = new HrEssPendingContractVO();
            row.setContractId(contract.getId());
            row.setContractNo(contract.getContractNo());
            row.setContractType(contract.getContractType());
            row.setStartDate(contract.getStartDate());
            row.setEndDate(contract.getEndDate());
            row.setSignStatus(contract.getSignStatus());
            row.setStatus(contract.getStatus());
            row.setCreateTime(contract.getCreateTime());
            row.setUpdateTime(contract.getUpdateTime());
            HrContractSignature signature = sigMap.get(contract.getId());
            if (signature != null) {
                row.setSignatureId(signature.getId());
                row.setSignMethod(signature.getSignMethod());
                row.setSignProcessInstanceId(signature.getProcessInstanceId());
                row.setExpireTime(signature.getExpireTime());
            }
            result.add(row);
        }
        return result;
    }

    private UnreadMessageBundle loadUnreadMessages(Long tenantId, Long employeeId) {
        HrEmployee employee = employeeMapper.selectById(employeeId);
        if (employee == null || employee.getUserId() == null) {
            return new UnreadMessageBundle(List.of(), 0L);
        }
        R<List<HrRemoteModels.MessageRecordVO>> listResp =
                authReferenceClient.listInternalMessages(tenantId, employee.getUserId(), true, 10);
        List<HrRemoteModels.MessageRecordVO> messages = listResp != null && listResp.isSuccess() && listResp.getData() != null
                ? listResp.getData() : List.of();
        R<Long> countResp = authReferenceClient.countUnreadInternalMessages(tenantId, employee.getUserId());
        long total = countResp != null && countResp.isSuccess() && countResp.getData() != null
                ? countResp.getData() : 0L;
        List<HrEssUnreadMessageVO> items = messages.stream().map(this::toUnreadMessageVO).toList();
        return new UnreadMessageBundle(items, total);
    }

    private HrSalarySlip composeSlip(Long tenantId, HrEmployeeComp comp, HrPayrollPeriod period) {
        String periodMonth = YearMonth.from(period.getEndDate()).toString();
        HrPayrollCalculationService.PayrollBase base = payrollCalculation.baseCompensation(comp, period);
        BigDecimal gross = base.gross();
        Map<String, BigDecimal> benefits = personalBenefits(tenantId, comp, period);
        BigDecimal personalBenefit = benefits.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal tax = BigDecimal.ZERO;
        BigDecimal deduction = personalBenefit.add(tax);
        BigDecimal net = gross.subtract(deduction).setScale(2, RoundingMode.HALF_UP);

        HrSalarySlip slip = new HrSalarySlip();
        slip.setTenantId(tenantId);
        slip.setEmployeeId(comp.getEmployeeId());
        slip.setPeriodMonth(periodMonth);
        slip.setGrossTotal(gross.setScale(2, RoundingMode.HALF_UP));
        slip.setDeductionTotal(deduction.setScale(2, RoundingMode.HALF_UP));
        slip.setNetTotal(net);
        slip.setTaxAmount(tax);
        slip.setBenefitAmount(personalBenefit.setScale(2, RoundingMode.HALF_UP));
        List<Map<String, Object>> components = buildSlipComponents(comp, comp.getTotalSalary(), tax, personalBenefit);
        components.add(base.snapshot());
        components.add(Map.of(
                "name", "周期及入职分摊差额",
                "type", "EARNING",
                "amount", gross.subtract(comp.getTotalSalary()),
                "sourceType", "PAYROLL_PRORATION_ADJUSTMENT"));
        components.add(Map.of(
                "name", "社保扣除月份快照",
                "type", "BENEFIT_SNAPSHOT",
                "amount", BigDecimal.ZERO,
                "months", benefits));
        slip.setComponents(components);
        slip.setPayDate(LocalDate.now());
        slip.setStatus("DRAFT");
        slip.setEmployeeConfirmed(false);
        slip.setDeleted(0);
        slip.setCreateBy(currentUserName());
        slip.setUpdateBy(currentUserName());
        return slip;
    }

    private void assertDigestValid(HrSalarySlip slip) {
        if (slip == null) {
            return;
        }
        String actual = computeDigest(slip);
        if (!StringUtils.hasText(slip.getDigestSha256())) {
            if (structuredTax(slip)) {
                if ("DRAFT".equals(slip.getStatus()) || "PENDING".equals(slip.getStatus())) {
                    return;
                }
                throw new HrBusinessException("SLIP_DIGEST_MISSING", "已确定工资单缺少防篡改摘要");
            }
            salarySlipMapper.updateDigest(slip.getTenantId(), slip.getId(), actual, LocalDateTime.now());
            slip.setDigestSha256(actual);
            return;
        }
        if (!actual.equalsIgnoreCase(slip.getDigestSha256())) {
            throw new HrBusinessException("SLIP_TAMPERED", "工资条摘要校验失败，记录ID：" + slip.getId());
        }
    }

    private String computeDigest(HrSalarySlip slip) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("tenantId", slip.getTenantId());
            payload.put("employeeId", slip.getEmployeeId());
            payload.put("periodMonth", slip.getPeriodMonth());
            payload.put("grossTotal", slip.getGrossTotal());
            payload.put("deductionTotal", slip.getDeductionTotal());
            payload.put("netTotal", slip.getNetTotal());
            payload.put("taxAmount", slip.getTaxAmount());
            payload.put("benefitAmount", slip.getBenefitAmount());
            payload.put("components", HrSalaryJsonTypeHandler.storageValue(slip.getComponents()));
            payload.put("payDate", slip.getPayDate());
            if (structuredTax(slip)) {
                payload.put("batchId", slip.getBatchId());
                payload.put("cumulativeTaxableIncome", slip.getCumulativeTaxableIncome());
                payload.put("cumulativeDeduction", slip.getCumulativeDeduction());
                payload.put("cumulativeTaxPayable", slip.getCumulativeTaxPayable());
                payload.put("cumulativeTaxPaid", slip.getCumulativeTaxPaid());
                payload.put("currentTax", slip.getCurrentTax());
            }
            Object canonical = structuredTax(slip) ? canonicalize(objectMapper.valueToTree(payload)) : payload;
            byte[] hash = digest.digest(objectMapper.writeValueAsString(canonical).getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(hash.length * 2);
            for (byte value : hash) {
                builder.append(String.format("%02x", value));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException | JsonProcessingException e) {
            throw new HrBusinessException("SLIP_DIGEST_ERROR", "工资条摘要生成失败");
        }
    }

    private boolean structuredTax(HrSalarySlip slip) {
        return slip.getComponents() != null
                && slip.getComponents().stream().anyMatch(row -> "TAX_SNAPSHOT".equals(row.get("type")));
    }

    private Object canonicalize(JsonNode node) {
        if (node.isObject()) {
            Map<String, Object> values = new TreeMap<>();
            node.fields().forEachRemaining(entry -> values.put(entry.getKey(), canonicalize(entry.getValue())));
            return values;
        }
        if (node.isArray()) {
            List<Object> values = new ArrayList<>();
            node.forEach(value -> values.add(canonicalize(value)));
            return values;
        }
        if (node.isNumber()) {
            return node.decimalValue().stripTrailingZeros().toPlainString();
        }
        if (node.isNull()) {
            return null;
        }
        if (node.isBoolean()) {
            return node.booleanValue();
        }
        return node.textValue();
    }

    private Map<String, BigDecimal> personalBenefits(Long tenantId, HrEmployeeComp comp, HrPayrollPeriod period) {
        String timing = payrollCalculation.basis(comp).path("benefitTiming").asText("FIRST_PAYROLL");
        if (!List.of("FIRST_PAYROLL", "LAST_PAYROLL").contains(timing)) {
            throw new HrBusinessException("PAYROLL_BASIS_INVALID", "社保扣除时点无效");
        }
        String startMonth = YearMonth.from(period.getStartDate()).toString();
        String endMonth = YearMonth.from(period.getEndDate()).toString();
        List<HrBenefitPayment> payments = benefitPaymentMapper
                .selectByEmployeeAndPeriodRange(tenantId, comp.getEmployeeId(), startMonth, endMonth);
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        for (HrBenefitPayment payment : payments) {
            if ("LAST_PAYROLL".equals(timing)
                    && YearMonth.parse(payment.getPeriodMonth()).atEndOfMonth().isAfter(period.getEndDate())) {
                continue;
            }
            result.merge(payment.getPeriodMonth(), HrRuleSupport.amount(payment.getPersonalAmount()), BigDecimal::add);
        }
        // 若尚未手工预生成月度社保实缴记录，则按员工参保方案及城市分险种基数上下限自动计算个人应扣额
        if (result.isEmpty()) {
            List<HrEmployeeBenefit> activeEnrollments = employeeBenefitMapper
                    .selectEmployeeBenefitList(tenantId, comp.getEmployeeId(), "ACTIVE");
            if (activeEnrollments != null && !activeEnrollments.isEmpty()) {
                Map<Long, HrBenefitScheme> schemes = loadSchemes(tenantId);
                for (YearMonth month = YearMonth.from(period.getStartDate());
                     !month.isAfter(YearMonth.from(period.getEndDate()));
                     month = month.plusMonths(1)) {
                    if ("LAST_PAYROLL".equals(timing) && month.atEndOfMonth().isAfter(period.getEndDate())) {
                        continue;
                    }
                    BigDecimal monthlyPersonal = BigDecimal.ZERO;
                    for (HrEmployeeBenefit enrollment : activeEnrollments) {
                        if (enrollment.getEffectiveDate() != null
                                && enrollment.getEffectiveDate().isAfter(month.atEndOfMonth())) {
                            continue;
                        }
                        HrBenefitScheme scheme = schemes.get(enrollment.getSchemeId());
                        BigDecimal declaredBase = enrollment.getBaseAmount() != null
                                ? enrollment.getBaseAmount()
                                : comp.getTotalSalary();
                        HrSocialSecurityCalculator.CalculationResult calc =
                                HrSocialSecurityCalculator.calculate(scheme, declaredBase);
                        monthlyPersonal = monthlyPersonal.add(calc.personalTotal());
                    }
                    if (monthlyPersonal.signum() > 0) {
                        result.merge(month.toString(), HrRuleSupport.amount(monthlyPersonal), BigDecimal::add);
                    }
                }
            }
        }
        Map<String, BigDecimal> used = new HashMap<>();
        for (HrSalarySlip prior : payrollCalculation.employeeSlips(comp.getEmployeeId())) {
            if (!PUBLISHED_SLIP_STATUSES.contains(String.valueOf(prior.getStatus()))) {
                continue;
            }
            Map<String, Object> snapshot = prior.getComponents() == null ? Map.of() : prior.getComponents().stream()
                    .filter(row -> "BENEFIT_SNAPSHOT".equals(row.get("type")))
                    .findFirst()
                    .orElse(Map.of());
            if (snapshot.get("months") instanceof Map<?, ?> months) {
                months.forEach((month, value) -> used.merge(
                        month.toString(), HrPayrollCalculationService.decimal(value), BigDecimal::add));
            } else {
                used.merge(prior.getPeriodMonth(), HrRuleSupport.amount(prior.getBenefitAmount()), BigDecimal::add);
            }
        }
        result.replaceAll((month, value) -> HrRuleSupport.amount(
                value.subtract(used.getOrDefault(month, BigDecimal.ZERO)).max(BigDecimal.ZERO)));
        return result;
    }

    private List<Map<String, Object>> buildSlipComponents(HrEmployeeComp comp,
                                                          BigDecimal gross,
                                                          BigDecimal tax,
                                                          BigDecimal personalBenefit) {
        Map<String, Object> componentValues = comp.getComponentValues();
        List<HrCompComponent> candidates = List.of();
        if (componentValues != null && !componentValues.isEmpty()) {
            List<Long> componentIds = HrPayrollComponentSnapshot.numericKeys(componentValues);
            candidates = compComponentMapper.selectByCodesOrIds(
                    comp.getTenantId(), componentValues.keySet(), componentIds);
        }
        List<Map<String, Object>> rows = HrPayrollComponentSnapshot.earnings(comp, gross, candidates);
        Map<String, Object> taxRow = new LinkedHashMap<>();
        taxRow.put("name", "个人所得税");
        taxRow.put("type", "DEDUCTION");
        taxRow.put("amount", tax);
        rows.add(taxRow);

        Map<String, Object> benefitRow = new LinkedHashMap<>();
        benefitRow.put("name", "社保公积金（个人）");
        benefitRow.put("type", "DEDUCTION");
        benefitRow.put("amount", personalBenefit);
        rows.add(benefitRow);
        return rows;
    }

    private Map<Long, HrBenefitScheme> loadSchemes(Long tenantId) {
        Map<Long, HrBenefitScheme> result = new HashMap<>();
        for (HrBenefitScheme scheme : benefitSchemeMapper.selectSchemeList(tenantId, null, 1)) {
            result.put(scheme.getId(), scheme);
        }
        return result;
    }

    private HrBenefitPayment composeBenefitPayment(Long tenantId,
                                                   HrEmployeeBenefit enrollment,
                                                   HrBenefitScheme scheme,
                                                   String periodMonth) {
        BigDecimal base = enrollment.getBaseAmount() == null ? BigDecimal.ZERO : enrollment.getBaseAmount();
        HrSocialSecurityCalculator.CalculationResult calc = HrSocialSecurityCalculator.calculate(scheme, base);

        HrBenefitPayment payment = new HrBenefitPayment();
        payment.setTenantId(tenantId);
        payment.setEmployeeId(enrollment.getEmployeeId());
        payment.setSchemeId(enrollment.getSchemeId());
        payment.setPeriodMonth(periodMonth);
        payment.setBaseAmount(base.setScale(2, RoundingMode.HALF_UP));
        payment.setPersonalAmount(calc.personalTotal());
        payment.setCompanyAmount(calc.companyTotal());
        payment.setItems(calc.toItemMaps());
        payment.setStatus("CALCULATED");
        payment.setPayDate(LocalDate.now());
        payment.setDeleted(0);
        payment.setCreateBy(currentUserName());
        payment.setUpdateBy(currentUserName());
        return payment;
    }

    private List<Map<String, Object>> buildBenefitItems(HrBenefitScheme scheme,
                                                        BigDecimal base,
                                                        BigDecimal personalRate,
                                                        BigDecimal companyRate) {
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("schemeCode", scheme == null ? null : scheme.getSchemeCode());
        item.put("schemeName", scheme == null ? null : scheme.getSchemeName());
        item.put("base", base);
        item.put("personalRate", personalRate);
        item.put("companyRate", companyRate);
        rows.add(item);
        return rows;
    }

    private BigDecimal resolveRate(HrBenefitScheme scheme, String key, BigDecimal fallback) {
        if (scheme == null || scheme.getBenefitConfig() == null) {
            return fallback;
        }
        JsonNode node = scheme.getBenefitConfig().get(key);
        if (node == null || node.isNull() || !node.isValueNode()) {
            return fallback;
        }
        try {
            return new BigDecimal(node.asText());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private HrBankCard loadBankCard(Long id) {
        if (id == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "银行卡 ID 不能为空");
        }
        HrBankCard card = bankCardMapper.selectById(id);
        if (card == null || !Objects.equals(card.getTenantId(), currentTenantId())
                || !Integer.valueOf(0).equals(card.getDeleted())) {
            throw new HrBusinessException("BANK_CARD_NOT_FOUND", "银行卡不存在：" + id);
        }
        return card;
    }

    private HrFamilyMember loadFamilyMember(Long id) {
        if (id == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "家庭成员 ID 不能为空");
        }
        HrFamilyMember member = familyMemberMapper.selectById(id);
        if (member == null || !Objects.equals(member.getTenantId(), currentTenantId())
                || !Integer.valueOf(0).equals(member.getDeleted())) {
            throw new HrBusinessException("FAMILY_NOT_FOUND", "家庭成员记录不存在：" + id);
        }
        return member;
    }

    private HrBankCard copyBankCard(HrBankCard src) {
        HrBankCard copy = new HrBankCard();
        copy.setId(src.getId());
        copy.setTenantId(src.getTenantId());
        copy.setEmployeeId(src.getEmployeeId());
        copy.setBankName(src.getBankName());
        copy.setBankBranch(src.getBankBranch());
        copy.setAccountNo(src.getAccountNo());
        copy.setAccountHolder(src.getAccountHolder());
        copy.setIsPrimary(src.getIsPrimary());
        copy.setStatus(src.getStatus());
        return copy;
    }

    private HrFamilyMember copyFamilyMember(HrFamilyMember src) {
        HrFamilyMember copy = new HrFamilyMember();
        copy.setId(src.getId());
        copy.setTenantId(src.getTenantId());
        copy.setEmployeeId(src.getEmployeeId());
        copy.setMemberName(src.getMemberName());
        copy.setRelationship(src.getRelationship());
        copy.setIdCardNo(src.getIdCardNo());
        copy.setBirthDate(src.getBirthDate());
        copy.setOccupation(src.getOccupation());
        copy.setPhone(src.getPhone());
        copy.setIsDependent(src.getIsDependent());
        copy.setRemark(src.getRemark());
        return copy;
    }

    private HrSalarySlipVO toSalarySlipVO(HrSalarySlip entity) {
        HrSalarySlipVO vo = new HrSalarySlipVO();
        vo.setId(entity.getId());
        vo.setEmployeeId(entity.getEmployeeId());
        vo.setBatchId(entity.getBatchId());
        vo.setCumulativeTaxableIncome(entity.getCumulativeTaxableIncome());
        vo.setCumulativeDeduction(entity.getCumulativeDeduction());
        vo.setCumulativeTaxPayable(entity.getCumulativeTaxPayable());
        vo.setCumulativeTaxPaid(entity.getCumulativeTaxPaid());
        vo.setCurrentTax(entity.getCurrentTax());
        vo.setPeriodMonth(entity.getPeriodMonth());
        vo.setGrossTotal(entity.getGrossTotal());
        vo.setDeductionTotal(entity.getDeductionTotal());
        vo.setNetTotal(entity.getNetTotal());
        vo.setTaxAmount(entity.getTaxAmount());
        vo.setBenefitAmount(entity.getBenefitAmount());
        vo.setComponents(entity.getComponents());
        vo.setPayDate(entity.getPayDate());
        vo.setStatus(entity.getStatus());
        vo.setEmployeeConfirmed(entity.getEmployeeConfirmed());
        vo.setConfirmedTime(entity.getConfirmedTime());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        vo.setCreateBy(entity.getCreateBy());
        vo.setUpdateBy(entity.getUpdateBy());
        return vo;
    }

    private HrBankCardVO toBankCardVO(HrBankCard entity) {
        HrBankCardVO vo = new HrBankCardVO();
        vo.setId(entity.getId());
        vo.setEmployeeId(entity.getEmployeeId());
        vo.setBankName(entity.getBankName());
        vo.setBankBranch(entity.getBankBranch());
        String accountNo = entity.getAccountNo();
        vo.setAccountNo(guardService.isPrivilegedUser() || !StringUtils.hasText(accountNo)
                ? accountNo
                : SensitiveUtils.maskByFieldName("account_no", accountNo));
        vo.setAccountHolder(entity.getAccountHolder());
        vo.setIsPrimary(entity.getIsPrimary());
        vo.setStatus(entity.getStatus());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        vo.setCreateBy(entity.getCreateBy());
        vo.setUpdateBy(entity.getUpdateBy());
        return vo;
    }

    private HrFamilyMemberVO toFamilyMemberVO(HrFamilyMember entity) {
        HrFamilyMemberVO vo = new HrFamilyMemberVO();
        vo.setId(entity.getId());
        vo.setEmployeeId(entity.getEmployeeId());
        vo.setMemberName(entity.getMemberName());
        vo.setRelationship(entity.getRelationship());
        boolean privileged = guardService.isPrivilegedUser();
        String idCardNo = entity.getIdCardNo();
        vo.setIdCardNo(privileged || !StringUtils.hasText(idCardNo)
                ? idCardNo
                : SensitiveUtils.maskByFieldName("id_card_no", idCardNo));
        vo.setBirthDate(entity.getBirthDate());
        vo.setOccupation(entity.getOccupation());
        String phone = entity.getPhone();
        vo.setPhone(privileged || !StringUtils.hasText(phone)
                ? phone
                : SensitiveUtils.maskByFieldName("phone", phone));
        vo.setIsDependent(entity.getIsDependent());
        vo.setRemark(entity.getRemark());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        vo.setCreateBy(entity.getCreateBy());
        vo.setUpdateBy(entity.getUpdateBy());
        return vo;
    }

    private HrBenefitPaymentVO toBenefitPaymentVO(HrBenefitPayment entity) {
        HrBenefitPaymentVO vo = new HrBenefitPaymentVO();
        vo.setId(entity.getId());
        vo.setEmployeeId(entity.getEmployeeId());
        vo.setSchemeId(entity.getSchemeId());
        vo.setPeriodMonth(entity.getPeriodMonth());
        vo.setBaseAmount(entity.getBaseAmount());
        vo.setCompanyAmount(entity.getCompanyAmount());
        vo.setPersonalAmount(entity.getPersonalAmount());
        vo.setItems(entity.getItems());
        vo.setStatus(entity.getStatus());
        vo.setPayDate(entity.getPayDate());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        vo.setCreateBy(entity.getCreateBy());
        vo.setUpdateBy(entity.getUpdateBy());
        return vo;
    }

    private HrCertificateRequestVO toCertificateVO(HrCertificateRequest entity) {
        HrCertificateRequestVO vo = new HrCertificateRequestVO();
        vo.setId(entity.getId());
        vo.setRequestNo(entity.getRequestNo());
        vo.setEmployeeId(entity.getEmployeeId());
        vo.setCertificateType(entity.getCertificateType());
        vo.setPurpose(entity.getPurpose());
        vo.setLanguage(entity.getLanguage());
        vo.setRecipientOrg(entity.getRecipientOrg());
        vo.setCopies(entity.getCopies());
        vo.setStatus(entity.getStatus());
        vo.setProcessInstanceId(entity.getProcessInstanceId());
        vo.setIssuedAt(entity.getIssuedAt());
        vo.setPdfFileId(entity.getPdfFileId());
        vo.setRemark(entity.getRemark());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        vo.setCreateBy(entity.getCreateBy());
        vo.setUpdateBy(entity.getUpdateBy());
        return vo;
    }

    private HrEmployeeContractVO toContractVO(HrEmployeeContract entity) {
        HrEmployeeContractVO vo = new HrEmployeeContractVO();
        vo.setId(entity.getId());
        vo.setEmployeeId(entity.getEmployeeId());
        vo.setContractType(entity.getContractType());
        vo.setContractNo(entity.getContractNo());
        vo.setSignDate(entity.getSignDate());
        vo.setStartDate(entity.getStartDate());
        vo.setEndDate(entity.getEndDate());
        vo.setStatus(entity.getStatus());
        vo.setSignStatus(entity.getSignStatus());
        vo.setSignedAt(entity.getSignedAt());
        vo.setAttachmentUrls(entity.getAttachmentUrls());
        vo.setCreateBy(entity.getCreateBy());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private HrContractSignatureVO toSignatureVO(HrContractSignature entity) {
        HrContractSignatureVO vo = new HrContractSignatureVO();
        vo.setId(entity.getId());
        vo.setContractId(entity.getContractId());
        vo.setSignerType(entity.getSignerType());
        vo.setSignerId(entity.getSignerId());
        vo.setSignMethod(entity.getSignMethod());
        vo.setSignStatus(entity.getSignStatus());
        vo.setSignTime(entity.getSignTime());
        vo.setSignatureFileId(entity.getSignatureFileId());
        vo.setProcessInstanceId(entity.getProcessInstanceId());
        vo.setExpireTime(entity.getExpireTime());
        vo.setRemark(entity.getRemark());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        vo.setCreateBy(entity.getCreateBy());
        vo.setUpdateBy(entity.getUpdateBy());
        return vo;
    }

    private HrEssUnreadMessageVO toUnreadMessageVO(HrRemoteModels.MessageRecordVO message) {
        HrEssUnreadMessageVO vo = new HrEssUnreadMessageVO();
        vo.setRecordId(message.getRecordId());
        vo.setTitle(message.getTitle());
        vo.setContent(message.getContent());
        vo.setMessageCategory(message.getMessageCategory());
        vo.setBizType(message.getBizType());
        vo.setBizId(message.getBizId());
        vo.setLinkUrl(message.getLinkUrl());
        vo.setReadFlag(message.getReadFlag());
        vo.setCreateTime(message.getCreateTime());
        return vo;
    }

    private void validatePeriodMonth(String periodMonth) {
        if (!StringUtils.hasText(periodMonth) || !PERIOD_MONTH_PATTERN.matcher(periodMonth).matches()) {
            throw new HrBusinessException("INVALID_PARAMETER",
                    "periodMonth 必须为 YYYY-MM 格式，当前值：" + periodMonth);
        }
    }

    private Long currentTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            return tenantId;
        }
        tenantId = UserContext.getTenantId();
        return tenantId == null ? 100000L : tenantId;
    }

    private String currentUserName() {
        return StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system";
    }

    private record UnreadMessageBundle(List<HrEssUnreadMessageVO> items, long total) {
    }
}
