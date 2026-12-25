package com.cloudflow.hr.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.hr.domain.dto.HrPayrollBasisRequest;
import com.cloudflow.hr.domain.dto.HrTaxDeductionPayload;
import com.cloudflow.hr.domain.dto.HrTaxProfilePayload;
import com.cloudflow.hr.domain.dto.compensation.HrPayrollPeriodPayload;
import com.cloudflow.hr.domain.dto.compensation.HrTaxSlabDetailPayload;
import com.cloudflow.hr.domain.dto.compensation.HrTaxSlabPayload;
import com.cloudflow.hr.domain.entity.HrCompStructure;
import com.cloudflow.hr.domain.entity.HrPayrollBatch;
import com.cloudflow.hr.domain.entity.HrPayrollPeriod;
import com.cloudflow.hr.domain.entity.HrSalarySlip;
import com.cloudflow.hr.domain.entity.HrTaxDeduction;
import com.cloudflow.hr.domain.entity.HrTaxProfile;
import com.cloudflow.hr.domain.entity.HrTaxSlab;
import com.cloudflow.hr.domain.entity.HrTaxSlabDetail;
import com.cloudflow.hr.domain.vo.compensation.HrCompStructureVO;
import com.cloudflow.hr.domain.vo.compensation.HrPayrollPeriodVO;
import com.cloudflow.hr.domain.vo.compensation.HrTaxDeductionVO;
import com.cloudflow.hr.domain.vo.compensation.HrTaxSlabDetailVO;
import com.cloudflow.hr.domain.vo.compensation.HrTaxSlabVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrCompStructureMapper;
import com.cloudflow.hr.mapper.HrHMapper;
import com.cloudflow.hr.mapper.HrPayrollBatchMapper;
import com.cloudflow.hr.mapper.HrPayrollPeriodMapper;
import com.cloudflow.hr.mapper.HrSalarySlipMapper;
import com.cloudflow.hr.mapper.HrTaxDeductionMapper;
import com.cloudflow.hr.mapper.HrTaxProfileMapper;
import com.cloudflow.hr.mapper.HrTaxSlabDetailMapper;
import com.cloudflow.hr.mapper.HrTaxSlabMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.cloudflow.hr.service.HrRuleSupport.flag;
import static com.cloudflow.hr.service.HrRuleSupport.tenantId;
import static com.cloudflow.hr.service.HrRuleSupport.userName;

@Service
@RequiredArgsConstructor
public class HrPayrollConfigurationService {

    private final HrRuleSupport support;
    private final HrDomainGuardService guardService;
    private final HrPayrollPeriodMapper periodMapper;
    private final HrPayrollBatchMapper batchMapper;
    private final HrTaxSlabMapper slabMapper;
    private final HrTaxSlabDetailMapper detailMapper;
    private final HrTaxProfileMapper profileMapper;
    private final HrTaxDeductionMapper deductionMapper;
    private final HrSalarySlipMapper slipMapper;
    private final HrRuleProofService proofService;
    private final HrCompStructureMapper structureMapper;
    private final HrHMapper hMapper;

    public List<HrPayrollPeriodVO> listPeriods(String status, String frequency) {
        List<HrPayrollPeriodVO> rows = periodMapper.selectPeriodList(tenantId(), status, frequency).stream()
                .map(this::toPeriodVO)
                .toList();
        support.audit("PAYROLL_CONFIG", null, "READ", Map.of("resource", "periods"));
        return rows;
    }

    public List<HrTaxSlabVO> listTaxSlabs(String status, String region) {
        List<HrTaxSlabVO> rows = slabMapper.selectSlabList(tenantId(), status, region).stream()
                .map(this::toTaxSlabVO)
                .toList();
        support.audit("PAYROLL_CONFIG", null, "READ", Map.of("resource", "tax-slabs"));
        return rows;
    }

    public List<HrTaxSlabDetailVO> listTaxSlabDetails(Long slabId) {
        List<HrTaxSlabDetailVO> rows = detailMapper.selectDetailList(tenantId(), slabId).stream()
                .map(this::toTaxSlabDetailVO)
                .toList();
        support.audit("PAYROLL_CONFIG", null, "READ", Map.of("resource", "tax-slab-details"));
        return rows;
    }

    public List<HrCompStructureVO> listStructures(String keyword, Integer status) {
        List<HrCompStructureVO> rows = structureMapper.selectStructureList(tenantId(), keyword, status).stream()
                .map(this::toStructureVO)
                .toList();
        support.audit("PAYROLL_CONFIG", null, "READ", Map.of("resource", "structures"));
        return rows;
    }

    public HrPayrollPeriod period(Long id) {
        HrPayrollPeriod period = id == null ? null : periodMapper.selectById(id);
        if (period == null || flag(period.getDeleted()) || !Objects.equals(period.getTenantId(), tenantId())) {
            throw new HrBusinessException("PERIOD_NOT_FOUND", "薪资周期不存在");
        }
        return period;
    }

    public void assertOpen(HrPayrollPeriod period) {
        if ("CLOSED".equals(period.getStatus())) {
            throw new HrBusinessException("PAYROLL_PERIOD_CLOSED", "薪资周期已关闭");
        }
    }

    public void saveBasis(Long id, HrPayrollBasisRequest request) {
        if (request == null || !List.of("MONTHLY", "PER_PERIOD").contains(String.valueOf(request.getSalaryBasis()))
                || !List.of("WORKDAYS", "CALENDAR_DAYS").contains(String.valueOf(request.getProrationBasis()))
                || !List.of("FIRST_PAYROLL", "LAST_PAYROLL").contains(String.valueOf(request.getBenefitTiming()))) {
            throw new HrBusinessException("PAYROLL_BASIS_INVALID", "请明确工资金额口径、入职及周期分摊方式、社保扣除时点");
        }
        support.locked("payroll-structure:" + id, () -> {
            HrCompStructure structure = structureMapper.selectById(id);
            if (structure == null || !Objects.equals(structure.getTenantId(), tenantId())) {
                throw new HrBusinessException("STRUCTURE_NOT_FOUND", "薪资结构不存在");
            }
            ObjectNode config = structure.getComponentConfig() != null && structure.getComponentConfig().isObject()
                    ? ((ObjectNode) structure.getComponentConfig()).deepCopy()
                    : JsonNodeFactory.instance.objectNode();
            config.putObject("payrollBasis")
                    .put("salaryBasis", request.getSalaryBasis())
                    .put("prorationBasis", request.getProrationBasis())
                    .put("benefitTiming", request.getBenefitTiming());
            structure.setComponentConfig(config);
            structure.setUpdateTime(LocalDateTime.now());
            structureMapper.updateById(structure);
            support.audit("PAYROLL_STRUCTURE", id, "CONFIGURE_BASIS", request);
            return null;
        });
    }

    public Long savePeriod(Long id, HrPayrollPeriodPayload payload) {
        if (payload == null || !StringUtils.hasText(payload.getPeriodName())
                || payload.getStartDate() == null || payload.getEndDate() == null
                || payload.getEndDate().isBefore(payload.getStartDate())
                || payload.getFrequency() == null
                || !List.of("MONTHLY", "SEMI_MONTHLY", "WEEKLY").contains(payload.getFrequency())) {
            throw new HrBusinessException("INVALID_PAYROLL_PERIOD", "薪资周期名称、日期范围及发薪频率无效");
        }
        return support.locked("payroll-period-config", () -> id == null
                ? savePeriodLocked(null, payload)
                : support.locked("payroll-period:" + id, () -> savePeriodLocked(id, payload)));
    }

    private Long savePeriodLocked(Long id, HrPayrollPeriodPayload payload) {
        if (id != null) {
            HrPayrollPeriod current = period(id);
            assertOpen(current);
            if (batchMapper.countActiveByPeriod(tenantId(), id) > 0) {
                throw new HrBusinessException("PAYROLL_PERIOD_IN_USE", "周期已有薪资批次，不可修改");
            }
            for (HrSalarySlip slip : slipMapper.selectStandaloneNonCancelledInRange(
                    tenantId(),
                    YearMonth.from(current.getStartDate()).toString(),
                    YearMonth.from(current.getEndDate()).toString())) {
                if (overlaps(slip, current)) {
                    throw new HrBusinessException("PAYROLL_PERIOD_IN_USE", "周期已有独立工资单或补正工资单，不可修改");
                }
            }
        }
        if (periodMapper.countOverlappingExcluding(tenantId(), id, payload.getStartDate(), payload.getEndDate()) > 0) {
            throw new HrBusinessException("PAYROLL_PERIOD_OVERLAP", "薪资周期日期不可重叠");
        }
        LocalDateTime now = LocalDateTime.now();
        if (id == null) {
            HrPayrollPeriod entity = new HrPayrollPeriod();
            entity.setTenantId(tenantId());
            entity.setPeriodName(payload.getPeriodName().trim());
            entity.setStartDate(payload.getStartDate());
            entity.setEndDate(payload.getEndDate());
            entity.setFrequency(payload.getFrequency());
            entity.setPayDate(payload.getPayDate());
            entity.setStatus("OPEN");
            entity.setRemark(payload.getRemark());
            entity.setDeleted(0);
            entity.setVersion(0);
            entity.setCreateBy(userName());
            entity.setUpdateBy(userName());
            entity.setCreateTime(now);
            entity.setUpdateTime(now);
            periodMapper.insert(entity);
            guardService.writeAuditLog("hr_payroll_period", entity.getPeriodId(), "CREATE", null, entity);
            return entity.getPeriodId();
        }
        HrPayrollPeriod existing = period(id);
        existing.setPeriodName(payload.getPeriodName().trim());
        existing.setStartDate(payload.getStartDate());
        existing.setEndDate(payload.getEndDate());
        existing.setFrequency(payload.getFrequency());
        existing.setPayDate(payload.getPayDate());
        existing.setStatus("OPEN");
        existing.setRemark(payload.getRemark());
        existing.setUpdateBy(userName());
        existing.setUpdateTime(now);
        periodMapper.updateById(existing);
        guardService.writeAuditLog("hr_payroll_period", id, "UPDATE", null, existing);
        return id;
    }

    private boolean overlaps(HrSalarySlip slip, HrPayrollPeriod period) {
        LocalDate from = YearMonth.parse(slip.getPeriodMonth()).atDay(1);
        LocalDate to = YearMonth.parse(slip.getPeriodMonth()).atEndOfMonth();
        Map<String, Object> snapshot = slip.getComponents() == null ? Map.of() : slip.getComponents().stream()
                .filter(row -> "TAX_SNAPSHOT".equals(row.get("type"))).findFirst().orElse(Map.of());
        if (snapshot.get("periodStart") != null && snapshot.get("periodEnd") != null) {
            from = LocalDate.parse(snapshot.get("periodStart").toString());
            to = LocalDate.parse(snapshot.get("periodEnd").toString());
        }
        return !to.isBefore(period.getStartDate()) && !from.isAfter(period.getEndDate());
    }

    public void closePeriod(Long id) {
        support.locked("payroll-period:" + id, () -> {
            HrPayrollPeriod period = period(id);
            if ("CLOSED".equals(period.getStatus())) {
                return null;
            }
            if (hMapper.pendingPayroll(tenantId(), id, null) > 0) {
                throw new HrBusinessException("OVERTIME_SETTLEMENT_PENDING", "工资周期存在未结清加班费，不能关闭");
            }
            for (HrSalarySlip slip : slipMapper.selectStandaloneUnfinishedInRange(
                    tenantId(),
                    YearMonth.from(period.getStartDate()).toString(),
                    YearMonth.from(period.getEndDate()).toString())) {
                if (overlaps(slip, period)) {
                    throw new HrBusinessException("PAYROLL_SLIP_PENDING", "周期仍有未发放的独立工资单或补正工资单");
                }
            }
            if (batchMapper.countUnfinishedByPeriod(tenantId(), id) > 0) {
                throw new HrBusinessException("PAYROLL_BATCH_PENDING", "周期仍有未发放或未取消的批次");
            }
            period.setStatus("CLOSED");
            period.setUpdateBy(userName());
            period.setUpdateTime(LocalDateTime.now());
            periodMapper.updateById(period);
            support.audit("PAYROLL_PERIOD", id, "CLOSE", Map.of());
            return null;
        });
    }

    public HrTaxSlab slab(Long id) {
        HrTaxSlab slab = id == null ? null : slabMapper.selectById(id);
        if (slab == null || flag(slab.getDeleted()) || !Objects.equals(slab.getTenantId(), tenantId())) {
            throw new HrBusinessException("TAX_TABLE_PENDING", HrPayrollTaxCalculator.PENDING_RATE_MESSAGE);
        }
        return slab;
    }

    public List<HrTaxSlabDetail> details(Long slabId) {
        slab(slabId);
        return detailMapper.selectDetailList(tenantId(), slabId);
    }

    public Long saveSlab(Long id, HrTaxSlabPayload payload) {
        if (payload == null || !StringUtils.hasText(payload.getSlabName()) || !StringUtils.hasText(payload.getRegion())
                || payload.getEffectiveFrom() == null
                || (payload.getEffectiveTo() != null && payload.getEffectiveTo().isBefore(payload.getEffectiveFrom()))
                || payload.getThresholdAmount() == null || payload.getThresholdAmount().signum() < 0
                || payload.getStatus() == null || !List.of("DRAFT", "ACTIVE", "INACTIVE").contains(payload.getStatus())) {
            throw new HrBusinessException("INVALID_TAX_TABLE", "税率表名称、地区、生效日期、起征点及状态无效");
        }
        return support.locked("tax-config", () -> {
            if (id != null) {
                slab(id);
            }
            if ("ACTIVE".equals(payload.getStatus())) {
                Set<String> roles = UserContext.getRoles();
                if (roles == null || (!roles.contains("admin") && !roles.contains("finance"))) {
                    throw new HrBusinessException("FORBIDDEN", "仅管理员或财务可启用税率表");
                }
                validateEntityDetails(id == null ? List.of() : details(id), true);
            }
            LocalDateTime now = LocalDateTime.now();
            Long savedId;
            if (id == null) {
                HrTaxSlab entity = new HrTaxSlab();
                entity.setTenantId(tenantId());
                entity.setSlabName(payload.getSlabName().trim());
                entity.setRegion(payload.getRegion().trim());
                entity.setEffectiveFrom(payload.getEffectiveFrom());
                entity.setEffectiveTo(payload.getEffectiveTo());
                entity.setThresholdAmount(payload.getThresholdAmount());
                entity.setStatus(payload.getStatus());
                entity.setRemark(payload.getRemark());
                entity.setDeleted(0);
                entity.setVersion(0);
                entity.setCreateBy(userName());
                entity.setUpdateBy(userName());
                entity.setCreateTime(now);
                entity.setUpdateTime(now);
                slabMapper.insert(entity);
                savedId = entity.getSlabId();
            } else {
                HrTaxSlab existing = slab(id);
                existing.setSlabName(payload.getSlabName().trim());
                existing.setRegion(payload.getRegion().trim());
                existing.setEffectiveFrom(payload.getEffectiveFrom());
                existing.setEffectiveTo(payload.getEffectiveTo());
                existing.setThresholdAmount(payload.getThresholdAmount());
                existing.setStatus(payload.getStatus());
                existing.setRemark(payload.getRemark());
                existing.setUpdateBy(userName());
                existing.setUpdateTime(now);
                slabMapper.updateById(existing);
                savedId = id;
            }
            support.audit("TAX_SLAB", savedId, "CONFIGURE", payload);
            return savedId;
        });
    }

    public void saveDetails(Long id, List<HrTaxSlabDetailPayload> payload) {
        support.locked("tax-config", () -> {
            HrTaxSlab slab = slab(id);
            if ("ACTIVE".equals(slab.getStatus())) {
                throw new HrBusinessException("TAX_TABLE_ACTIVE", "请先停用税率表再修改档位，历史工资单快照保留");
            }
            validatePayloadDetails(payload, false);
            detailMapper.deleteForReplacement(tenantId(), id);
            LocalDateTime now = LocalDateTime.now();
            for (HrTaxSlabDetailPayload item : payload) {
                HrTaxSlabDetail entity = new HrTaxSlabDetail();
                entity.setTenantId(tenantId());
                entity.setSlabId(id);
                entity.setLevelNo(item.getLevelNo());
                entity.setFromAmount(item.getFromAmount());
                entity.setToAmount(item.getToAmount());
                entity.setTaxRate(item.getTaxRate());
                entity.setQuickDeduction(item.getQuickDeduction());
                entity.setDeleted(0);
                entity.setVersion(0);
                entity.setCreateBy(userName());
                entity.setUpdateBy(userName());
                entity.setCreateTime(now);
                entity.setUpdateTime(now);
                detailMapper.insert(entity);
            }
            support.audit("TAX_SLAB", id, "CONFIGURE_DETAILS", payload);
            return null;
        });
    }

    private void validateEntityDetails(List<HrTaxSlabDetail> details, boolean activating) {
        if (details == null || details.isEmpty() || (activating && details.size() != 7)) {
            throw new HrBusinessException("INVALID_TAX_TABLE", "启用中国税率表前须核定完整7档税率");
        }
        if (details.stream().anyMatch(detail -> detail == null || detail.getLevelNo() == null || detail.getLevelNo() < 1)
                || details.stream().map(HrTaxSlabDetail::getLevelNo).distinct().count() != details.size()) {
            throw new HrBusinessException("INVALID_TAX_TABLE", "税率档次须为不同的正整数");
        }
        HrPayrollTaxCalculator.validate(details.stream().map(detail -> new HrPayrollTaxCalculator.Bracket(
                detail.getFromAmount(), detail.getToAmount(), detail.getTaxRate(), detail.getQuickDeduction())).toList());
    }

    private void validatePayloadDetails(List<HrTaxSlabDetailPayload> details, boolean activating) {
        if (details == null || details.isEmpty() || (activating && details.size() != 7)) {
            throw new HrBusinessException("INVALID_TAX_TABLE", "启用中国税率表前须核定完整7档税率");
        }
        if (details.stream().anyMatch(detail -> detail == null || detail.getLevelNo() == null || detail.getLevelNo() < 1)
                || details.stream().map(HrTaxSlabDetailPayload::getLevelNo).distinct().count() != details.size()) {
            throw new HrBusinessException("INVALID_TAX_TABLE", "税率档次须为不同的正整数");
        }
        HrPayrollTaxCalculator.validate(details.stream().map(detail -> new HrPayrollTaxCalculator.Bracket(
                detail.getFromAmount(), detail.getToAmount(), detail.getTaxRate(), detail.getQuickDeduction())).toList());
    }

    public Long saveProfile(Long id, HrTaxProfilePayload payload) {
        guardService.assertSensitiveCompWriteAllowed("hr_tax_profile");
        if (payload == null) {
            throw new HrBusinessException("INVALID_TAX_PROFILE", "税档不能为空");
        }
        support.assertEmployeeScope(payload.getEmployeeId());
        HrTaxSlab selectedSlab = slab(payload.getTaxSlabId());
        return support.locked("tax-profile:" + payload.getEmployeeId(), () -> {
            if (id != null) {
                HrTaxProfile old = profileMapper.selectById(id);
                if (old == null || !Objects.equals(old.getTenantId(), tenantId())
                        || !Objects.equals(old.getEmployeeId(), payload.getEmployeeId())) {
                    throw new HrBusinessException("INVALID_TAX_PROFILE", "税档不属于该员工");
                }
            }
            if (profileMapper.selectCount(new LambdaQueryWrapper<HrTaxProfile>()
                    .eq(HrTaxProfile::getTenantId, tenantId())
                    .eq(HrTaxProfile::getEmployeeId, payload.getEmployeeId())
                    .ne(id != null, HrTaxProfile::getId, id)) > 0) {
                throw new HrBusinessException("TAX_PROFILE_EXISTS", "该员工已有税档，请修改现有税档");
            }
            LocalDateTime now = LocalDateTime.now();
            if (id == null) {
                HrTaxProfile entity = new HrTaxProfile();
                entity.setTenantId(tenantId());
                entity.setEmployeeId(payload.getEmployeeId());
                entity.setTaxResidenceCity(payload.getTaxResidenceCity());
                entity.setTaxSlabId(payload.getTaxSlabId());
                entity.setThreshold(payload.getThreshold() != null ? payload.getThreshold() : selectedSlab.getThresholdAmount());
                entity.setTaxConfig(payload.getTaxConfig());
                entity.setStatus(StringUtils.hasText(payload.getStatus()) ? payload.getStatus() : "ACTIVE");
                entity.setVersion(0);
                entity.setCreateTime(now);
                entity.setUpdateTime(now);
                profileMapper.insert(entity);
                guardService.writeAuditLog("hr_tax_profile", entity.getId(), "CREATE", null, entity);
                return entity.getId();
            }
            HrTaxProfile existing = profileMapper.selectById(id);
            existing.setTaxResidenceCity(payload.getTaxResidenceCity());
            existing.setTaxSlabId(payload.getTaxSlabId());
            if (payload.getThreshold() != null) {
                existing.setThreshold(payload.getThreshold());
            }
            if (payload.getTaxConfig() != null) {
                existing.setTaxConfig(payload.getTaxConfig());
            }
            if (payload.getStatus() != null) {
                existing.setStatus(payload.getStatus());
            }
            existing.setUpdateTime(now);
            profileMapper.updateById(existing);
            guardService.writeAuditLog("hr_tax_profile", id, "UPDATE", null, existing);
            return id;
        });
    }

    public Long saveDeduction(Long id, HrTaxDeductionPayload payload) {
        guardService.assertSensitiveCompWriteAllowed("hr_tax_deduction");
        return saveDeduction(id, payload, false);
    }

    public Long saveMyDeduction(Long id, HrTaxDeductionPayload payload) {
        return saveDeduction(id, payload, true);
    }

    private Long saveDeduction(Long id, HrTaxDeductionPayload payload, boolean ownDeclaration) {
        if (payload == null || payload.getAmount() == null || payload.getAmount().signum() < 0
                || !StringUtils.hasText(payload.getDeductionType())
                || payload.getStartDate() == null
                || (payload.getEndDate() != null && payload.getEndDate().isBefore(payload.getStartDate()))) {
            throw new HrBusinessException("INVALID_TAX_DEDUCTION", "专项扣除类别、金额及有效期无效");
        }
        support.assertEmployeeScope(payload.getEmployeeId());
        return support.locked("tax-deduction:" + payload.getEmployeeId(), () -> {
            if (ownDeclaration && (UserContext.getUserId() == null
                    || !Objects.equals(support.employee(payload.getEmployeeId()).getUserId(), UserContext.getUserId()))) {
                throw new HrBusinessException("FORBIDDEN_CROSS_EMPLOYEE", "员工自助仅可申报本人的专项扣除");
            }
            if (id != null && !Objects.equals(deduction(id).getEmployeeId(), payload.getEmployeeId())) {
                throw new HrBusinessException("INVALID_TAX_DEDUCTION", "不可变更申报员工");
            }
            if (StringUtils.hasText(payload.getProofFileUrl())
                    && (id == null || !Objects.equals(deduction(id).getProofFileUrl(), payload.getProofFileUrl()))) {
                proofService.requireOwned(payload.getProofFileUrl(), "HR_TAX_PROOF");
            }
            Long savedId = saveDeclarationRow(id, payload);
            support.audit("TAX_DEDUCTION", savedId, "DECLARE", Map.of("employeeId", payload.getEmployeeId()));
            return savedId;
        });
    }

    private Long saveDeclarationRow(Long id, HrTaxDeductionPayload payload) {
        HrTaxDeduction row = id == null ? new HrTaxDeduction() : deduction(id);
        LocalDateTime now = LocalDateTime.now();
        if (id == null) {
            row.setTenantId(tenantId());
            row.setEmployeeId(payload.getEmployeeId());
            row.setDeleted(0);
            row.setVersion(0);
            row.setCreateBy(userName());
            row.setCreateTime(now);
        }
        row.setDeductionType(payload.getDeductionType());
        row.setAmount(payload.getAmount());
        row.setStartDate(payload.getStartDate());
        row.setEndDate(payload.getEndDate());
        row.setProofFileUrl(payload.getProofFileUrl());
        row.setRemark(payload.getRemark());
        row.setStatus("ACTIVE");
        row.setDeclareStatus(StringUtils.hasText(payload.getProofFileUrl()) ? "PROOF_SUBMITTED" : "DECLARED");
        row.setVerifyBy(null);
        row.setVerifyTime(null);
        row.setRejectReason(null);
        row.setUpdateBy(userName());
        row.setUpdateTime(now);
        if (id == null) {
            deductionMapper.insert(row);
        } else {
            UpdateWrapper<HrTaxDeduction> update = new UpdateWrapper<>();
            update.eq("id", id)
                    .eq("tenant_id", tenantId())
                    .eq("employee_id", payload.getEmployeeId())
                    .eq("deleted", 0)
                    .set("verify_by", null)
                    .set("verify_time", null)
                    .set("reject_reason", null)
                    .set(row.getEndDate() == null, "end_date", null)
                    .set(row.getProofFileUrl() == null, "proof_file_url", null)
                    .set(row.getRemark() == null, "remark", null);
            if (deductionMapper.update(row, update) != 1) {
                throw new HrBusinessException("DEDUCTION_UPDATE_CONFLICT", "专项扣除已变更，请刷新后重试");
            }
        }
        return row.getId();
    }

    public void verifyDeduction(Long id, boolean approved, String reason) {
        HrTaxDeduction initial = deduction(id);
        support.locked("tax-deduction:" + initial.getEmployeeId(), () -> {
            HrTaxDeduction row = deduction(id);
            if (!"PROOF_SUBMITTED".equals(row.getDeclareStatus()) || !StringUtils.hasText(row.getProofFileUrl())) {
                throw new HrBusinessException("DEDUCTION_PROOF_REQUIRED", "仅已举证的申报可审核");
            }
            if (Objects.equals(support.employee(row.getEmployeeId()).getUserId(), UserContext.getUserId())) {
                throw new HrBusinessException("DEDUCTION_SELF_REVIEW", "不可审核本人的专项扣除证明");
            }
            if (!approved && !StringUtils.hasText(reason)) {
                throw new HrBusinessException("REASON_REQUIRED", "驳回须填写原因");
            }
            row.setDeclareStatus(approved ? "VERIFIED" : "REJECTED");
            row.setVerifyBy(UserContext.getUserId());
            row.setVerifyTime(LocalDateTime.now());
            row.setRejectReason(approved ? "" : reason);
            deductionMapper.updateById(row);
            support.audit("TAX_DEDUCTION", id, "VERIFY", Map.of("approved", approved));
            return null;
        });
    }

    public HrTaxDeduction deduction(Long id) {
        HrTaxDeduction row = id == null ? null : deductionMapper.selectById(id);
        if (row == null || flag(row.getDeleted()) || !Objects.equals(row.getTenantId(), tenantId())) {
            throw new HrBusinessException("DEDUCTION_NOT_FOUND", "专项扣除申报不存在");
        }
        support.assertEmployeeScope(row.getEmployeeId());
        return row;
    }

    public List<HrTaxDeduction> employeeDeductions(Long employeeId) {
        support.assertEmployeeScope(employeeId);
        List<HrTaxDeduction> rows = deductionMapper.selectTaxDeductionList(tenantId(), employeeId, null);
        support.audit("TAX_DEDUCTION", null, "READ_MINE", Map.of("employeeId", employeeId));
        return rows;
    }

    public List<HrTaxDeductionVO> employeeDeductionVOs(Long employeeId) {
        return employeeDeductions(employeeId).stream()
                .map(this::toTaxDeductionVO)
                .toList();
    }

    @Audit(name = "删除个税扣除申报", spel = "#id", highRisk = true)
    public void deleteDeduction(Long id) {
        guardService.assertSensitiveCompWriteAllowed("hr_tax_deduction");
        HrTaxDeduction row = deduction(id);
        support.locked("tax-deduction:" + row.getEmployeeId(), () -> {
            row.setDeleted(1);
            row.setUpdateBy(userName());
            row.setUpdateTime(LocalDateTime.now());
            deductionMapper.updateById(row);
            support.audit("TAX_DEDUCTION", id, "DELETE", Map.of());
            return null;
        });
    }

    private HrPayrollPeriodVO toPeriodVO(HrPayrollPeriod entity) {
        HrPayrollPeriodVO vo = new HrPayrollPeriodVO();
        vo.setPeriodId(entity.getPeriodId());
        vo.setPeriodName(entity.getPeriodName());
        vo.setStartDate(entity.getStartDate());
        vo.setEndDate(entity.getEndDate());
        vo.setFrequency(entity.getFrequency());
        vo.setPayDate(entity.getPayDate());
        vo.setStatus(entity.getStatus());
        vo.setRemark(entity.getRemark());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private HrTaxSlabVO toTaxSlabVO(HrTaxSlab entity) {
        HrTaxSlabVO vo = new HrTaxSlabVO();
        vo.setSlabId(entity.getSlabId());
        vo.setSlabName(entity.getSlabName());
        vo.setRegion(entity.getRegion());
        vo.setEffectiveFrom(entity.getEffectiveFrom());
        vo.setEffectiveTo(entity.getEffectiveTo());
        vo.setThresholdAmount(entity.getThresholdAmount());
        vo.setStatus(entity.getStatus());
        vo.setRemark(entity.getRemark());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private HrTaxSlabDetailVO toTaxSlabDetailVO(HrTaxSlabDetail entity) {
        HrTaxSlabDetailVO vo = new HrTaxSlabDetailVO();
        vo.setSlabDetailId(entity.getSlabDetailId());
        vo.setSlabId(entity.getSlabId());
        vo.setLevelNo(entity.getLevelNo());
        vo.setFromAmount(entity.getFromAmount());
        vo.setToAmount(entity.getToAmount());
        vo.setTaxRate(entity.getTaxRate());
        vo.setQuickDeduction(entity.getQuickDeduction());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private HrCompStructureVO toStructureVO(HrCompStructure entity) {
        HrCompStructureVO vo = new HrCompStructureVO();
        vo.setId(entity.getId());
        vo.setStructureCode(entity.getStructureCode());
        vo.setStructureName(entity.getStructureName());
        vo.setDescription(entity.getDescription());
        vo.setStatus(entity.getStatus());
        vo.setComponentConfig(entity.getComponentConfig());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private HrTaxDeductionVO toTaxDeductionVO(HrTaxDeduction entity) {
        HrTaxDeductionVO vo = new HrTaxDeductionVO();
        vo.setId(entity.getId());
        vo.setEmployeeId(entity.getEmployeeId());
        vo.setDeductionType(entity.getDeductionType());
        vo.setAmount(entity.getAmount());
        vo.setStartDate(entity.getStartDate());
        vo.setEndDate(entity.getEndDate());
        vo.setStatus(entity.getStatus());
        vo.setDeclareStatus(entity.getDeclareStatus());
        vo.setProofFileUrl(entity.getProofFileUrl());
        vo.setVerifyBy(entity.getVerifyBy());
        vo.setVerifyTime(entity.getVerifyTime());
        vo.setRejectReason(entity.getRejectReason());
        vo.setRemark(entity.getRemark());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }
}
