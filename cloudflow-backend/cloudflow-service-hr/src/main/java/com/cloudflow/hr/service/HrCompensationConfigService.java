package com.cloudflow.hr.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.hr.domain.dto.HrBenefitSchemePayload;
import com.cloudflow.hr.domain.dto.HrCompChangePayload;
import com.cloudflow.hr.domain.dto.HrCompComponentPayload;
import com.cloudflow.hr.domain.dto.HrCompGradePayload;
import com.cloudflow.hr.domain.dto.HrCompStructurePayload;
import com.cloudflow.hr.domain.dto.HrEmployeeBenefitPayload;
import com.cloudflow.hr.domain.dto.HrEmployeeCompPayload;
import com.cloudflow.hr.domain.dto.compensation.HrCompCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrBenefitScheme;
import com.cloudflow.hr.domain.entity.HrCompChange;
import com.cloudflow.hr.domain.entity.HrCompComponent;
import com.cloudflow.hr.domain.entity.HrCompGrade;
import com.cloudflow.hr.domain.entity.HrCompStructure;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrEmployeeBenefit;
import com.cloudflow.hr.domain.entity.HrEmployeeComp;
import com.cloudflow.hr.domain.entity.HrPosition;
import com.cloudflow.hr.domain.entity.HrTaxDeduction;
import com.cloudflow.hr.domain.entity.HrTaxProfile;
import com.cloudflow.hr.domain.vo.compensation.HrBenefitSchemeVO;
import com.cloudflow.hr.domain.vo.compensation.HrCompChangeVO;
import com.cloudflow.hr.domain.vo.compensation.HrCompComponentVO;
import com.cloudflow.hr.domain.vo.compensation.HrCompGradeVO;
import com.cloudflow.hr.domain.vo.compensation.HrCompStructureVO;
import com.cloudflow.hr.domain.vo.compensation.HrEmployeeBenefitVO;
import com.cloudflow.hr.domain.vo.compensation.HrEmployeeCompVO;
import com.cloudflow.hr.domain.vo.compensation.HrTaxDeductionVO;
import com.cloudflow.hr.domain.vo.compensation.HrTaxProfileVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrBenefitSchemeMapper;
import com.cloudflow.hr.mapper.HrCompChangeMapper;
import com.cloudflow.hr.mapper.HrCompComponentMapper;
import com.cloudflow.hr.mapper.HrCompGradeMapper;
import com.cloudflow.hr.mapper.HrCompStructureMapper;
import com.cloudflow.hr.mapper.HrEmployeeBenefitMapper;
import com.cloudflow.hr.mapper.HrEmployeeCompMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrPerformanceSalaryAdjustmentMapper;
import com.cloudflow.hr.mapper.HrPositionMapper;
import com.cloudflow.hr.mapper.HrTaxDeductionMapper;
import com.cloudflow.hr.mapper.HrTaxProfileMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * HR 薪酬、社保福利与个税档案配置服务（强类型领域服务实现）。
 */
@Service
@RequiredArgsConstructor
public class HrCompensationConfigService {

    private static final Set<String> SYSTEM_COMP_CHANGE_SOURCES = Set.of("HR_OVERTIME", "HR_REFERRAL", "CRM_COMMISSION");
    private static final Set<String> BASE_SALARY_CHANGE_TYPES = Set.of("ADJUST", "PERFORMANCE", "PROMOTION", "PROBATION", "DEMOTION");

    private final HrCompComponentMapper componentMapper;
    private final HrCompStructureMapper structureMapper;
    private final HrCompGradeMapper gradeMapper;
    private final HrEmployeeCompMapper employeeCompMapper;
    private final HrCompChangeMapper compChangeMapper;
    private final HrPerformanceSalaryAdjustmentMapper performanceSalaryAdjustmentMapper;
    private final HrBenefitSchemeMapper benefitSchemeMapper;
    private final HrEmployeeBenefitMapper employeeBenefitMapper;
    private final HrTaxProfileMapper taxProfileMapper;
    private final HrTaxDeductionMapper taxDeductionMapper;
    private final HrEmployeeMapper employeeMapper;
    private final HrPositionMapper positionMapper;
    private final HrDomainGuardService guardService;
    private final HrWorkflowBridgeService workflowBridgeService;

    // ==================== 薪酬项 ====================

    public List<HrCompComponentVO> listComponents(HrCompCommonQueryDTO query) {
        Long tenantId = guardService.currentTenantId();
        Integer status = parseInteger(query == null ? null : query.getStatus());
        String keyword = query == null ? null : query.getKeyword();
        return componentMapper.selectComponentList(tenantId, keyword, status).stream()
                .map(this::toComponentVO)
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createComponent(HrCompComponentPayload payload) {
        if (payload == null || !StringUtils.hasText(payload.getComponentCode()) || !StringUtils.hasText(payload.getComponentName())) {
            throw new HrBusinessException("INVALID_COMP_COMPONENT", "薪酬项编码和名称不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        HrCompComponent entity = new HrCompComponent();
        entity.setTenantId(guardService.currentTenantId());
        entity.setComponentCode(payload.getComponentCode().trim());
        entity.setComponentName(payload.getComponentName().trim());
        entity.setComponentType(payload.getComponentType());
        entity.setCategory(payload.getCategory());
        entity.setTaxable(payload.getTaxable() == null ? 1 : payload.getTaxable());
        entity.setSortOrder(payload.getSortOrder() == null ? 0 : payload.getSortOrder());
        entity.setStatus(payload.getStatus() == null ? 1 : payload.getStatus());
        entity.setVersion(0);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        componentMapper.insert(entity);
        guardService.writeAuditLog("hr_comp_component", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateComponent(Long id, HrCompComponentPayload payload) {
        HrCompComponent existing = requireComponent(id);
        HrCompComponent snapshot = copyComponent(existing);
        if (payload.getComponentCode() != null) {
            existing.setComponentCode(payload.getComponentCode().trim());
        }
        if (payload.getComponentName() != null) {
            existing.setComponentName(payload.getComponentName().trim());
        }
        if (payload.getComponentType() != null) {
            existing.setComponentType(payload.getComponentType());
        }
        if (payload.getCategory() != null) {
            existing.setCategory(payload.getCategory());
        }
        if (payload.getTaxable() != null) {
            existing.setTaxable(payload.getTaxable());
        }
        if (payload.getSortOrder() != null) {
            existing.setSortOrder(payload.getSortOrder());
        }
        if (payload.getStatus() != null) {
            existing.setStatus(payload.getStatus());
        }
        existing.setUpdateTime(LocalDateTime.now());
        componentMapper.updateById(existing);
        guardService.writeAuditLog("hr_comp_component", id, "UPDATE", snapshot, existing);
    }

    @Audit(name = "删除薪酬项", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteComponent(Long id) {
        HrCompComponent existing = requireComponent(id);
        componentMapper.deleteById(id);
        guardService.writeAuditLog("hr_comp_component", id, "DELETE", existing, null);
    }

    // ==================== 薪酬结构 ====================

    public List<HrCompStructureVO> listStructures(HrCompCommonQueryDTO query) {
        Long tenantId = guardService.currentTenantId();
        Integer status = parseInteger(query == null ? null : query.getStatus());
        String keyword = query == null ? null : query.getKeyword();
        return structureMapper.selectStructureList(tenantId, keyword, status).stream()
                .map(this::toStructureVO)
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createStructure(HrCompStructurePayload payload) {
        if (payload == null || !StringUtils.hasText(payload.getStructureCode()) || !StringUtils.hasText(payload.getStructureName())) {
            throw new HrBusinessException("INVALID_COMP_STRUCTURE", "薪酬结构编码和名称不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        HrCompStructure entity = new HrCompStructure();
        entity.setTenantId(guardService.currentTenantId());
        entity.setStructureCode(payload.getStructureCode().trim());
        entity.setStructureName(payload.getStructureName().trim());
        entity.setDescription(payload.getDescription());
        entity.setStatus(payload.getStatus() == null ? 1 : payload.getStatus());
        entity.setComponentConfig(payload.getComponentConfig());
        entity.setVersion(0);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        structureMapper.insert(entity);
        guardService.writeAuditLog("hr_comp_structure", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateStructure(Long id, HrCompStructurePayload payload) {
        HrCompStructure existing = requireStructure(id);
        HrCompStructure snapshot = copyStructure(existing);
        if (payload.getStructureCode() != null) {
            existing.setStructureCode(payload.getStructureCode().trim());
        }
        if (payload.getStructureName() != null) {
            existing.setStructureName(payload.getStructureName().trim());
        }
        if (payload.getDescription() != null) {
            existing.setDescription(payload.getDescription());
        }
        if (payload.getStatus() != null) {
            existing.setStatus(payload.getStatus());
        }
        if (payload.getComponentConfig() != null) {
            existing.setComponentConfig(payload.getComponentConfig());
        }
        existing.setUpdateTime(LocalDateTime.now());
        structureMapper.updateById(existing);
        guardService.writeAuditLog("hr_comp_structure", id, "UPDATE", snapshot, existing);
    }

    @Audit(name = "删除薪资结构", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteStructure(Long id) {
        HrCompStructure existing = requireStructure(id);
        structureMapper.deleteById(id);
        guardService.writeAuditLog("hr_comp_structure", id, "DELETE", existing, null);
    }

    // ==================== 薪级带宽 ====================

    public List<HrCompGradeVO> listGrades(HrCompCommonQueryDTO query) {
        Long tenantId = guardService.currentTenantId();
        Integer status = parseInteger(query == null ? null : query.getStatus());
        String keyword = query == null ? null : query.getKeyword();
        return gradeMapper.selectGradeList(tenantId, keyword, status).stream()
                .map(this::toGradeVO)
                .map(vo -> guardService.maskIfNotPrivileged(vo, HrCompGradeVO.class))
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createGrade(HrCompGradePayload payload) {
        guardService.assertSensitiveCompWriteAllowed("hr_comp_grade");
        if (payload == null || !StringUtils.hasText(payload.getGradeCode()) || !StringUtils.hasText(payload.getGradeName())) {
            throw new HrBusinessException("INVALID_COMP_GRADE", "薪级编码和名称不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        HrCompGrade entity = new HrCompGrade();
        entity.setTenantId(guardService.currentTenantId());
        entity.setGradeCode(payload.getGradeCode().trim());
        entity.setGradeName(payload.getGradeName().trim());
        entity.setLevelId(payload.getLevelId());
        entity.setMinSalary(payload.getMinSalary());
        entity.setMidSalary(payload.getMidSalary());
        entity.setMaxSalary(payload.getMaxSalary());
        entity.setCurrency(StringUtils.hasText(payload.getCurrency()) ? payload.getCurrency() : "CNY");
        entity.setStatus(payload.getStatus() == null ? 1 : payload.getStatus());
        entity.setVersion(0);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        gradeMapper.insert(entity);
        guardService.writeAuditLog("hr_comp_grade", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Audit(name = "删除薪级档次", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteGrade(Long id) {
        guardService.assertSensitiveCompWriteAllowed("hr_comp_grade");
        HrCompGrade existing = requireGrade(id);
        gradeMapper.deleteById(id);
        guardService.writeAuditLog("hr_comp_grade", id, "DELETE", existing, null);
    }

    // ==================== 员工定薪 ====================

    public List<HrEmployeeCompVO> listEmployeeComps(HrCompCommonQueryDTO query) {
        Long tenantId = guardService.currentTenantId();
        List<HrEmployeeComp> rows = employeeCompMapper.selectEmployeeCompList(
                tenantId,
                query == null ? null : query.getEmployeeId(),
                query == null ? null : query.getStructureId(),
                query == null ? null : query.getGradeId(),
                query == null ? null : query.getStatus());
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, HrEmployee> employeeMap = loadEmployeeMap(
                rows.stream().map(HrEmployeeComp::getEmployeeId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, HrCompStructure> structureMap = loadStructureMap(
                rows.stream().map(HrEmployeeComp::getStructureId).filter(Objects::nonNull).collect(Collectors.toSet()));
        return rows.stream()
                .map(row -> toEmployeeCompVO(row, employeeMap.get(row.getEmployeeId()), structureMap.get(row.getStructureId())))
                .map(vo -> guardService.maskIfNotPrivileged(vo, HrEmployeeCompVO.class))
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createEmployeeComp(HrEmployeeCompPayload payload) {
        guardService.assertSensitiveCompWriteAllowed("hr_employee_comp");
        if (payload == null || payload.getEmployeeId() == null) {
            throw new HrBusinessException("INVALID_EMPLOYEE_COMP", "员工 ID 不能为空");
        }
        Long tenantId = guardService.currentTenantId();
        LocalDateTime now = LocalDateTime.now();
        String userName = guardService.currentUserName();

        HrEmployeeComp entity = new HrEmployeeComp();
        entity.setTenantId(tenantId);
        entity.setEmployeeId(payload.getEmployeeId());
        entity.setStructureId(payload.getStructureId());
        entity.setGradeId(payload.getGradeId());
        entity.setComponentValues(payload.getComponentValues());
        entity.setTotalSalary(payload.getTotalSalary());
        entity.setEffectiveDate(payload.getEffectiveDate());
        entity.setStatus(StringUtils.hasText(payload.getStatus()) ? payload.getStatus() : "ACTIVE");
        entity.setDeleted(0);
        entity.setVersion(0);
        entity.setCreateBy(userName);
        entity.setUpdateBy(userName);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);

        applyCompGradeAutoFill(entity);

        employeeCompMapper.insert(entity);
        guardService.writeAuditLog("hr_employee_comp", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateEmployeeComp(Long id, HrEmployeeCompPayload payload) {
        guardService.assertSensitiveCompWriteAllowed("hr_employee_comp");
        HrEmployeeComp existing = requireEmployeeComp(id);
        HrEmployeeComp snapshot = copyEmployeeComp(existing);
        if (payload.getStructureId() != null) {
            existing.setStructureId(payload.getStructureId());
        }
        if (payload.getGradeId() != null) {
            existing.setGradeId(payload.getGradeId());
        }
        if (payload.getComponentValues() != null) {
            existing.setComponentValues(payload.getComponentValues());
        }
        if (payload.getTotalSalary() != null) {
            existing.setTotalSalary(payload.getTotalSalary());
        }
        if (payload.getEffectiveDate() != null) {
            existing.setEffectiveDate(payload.getEffectiveDate());
        }
        if (payload.getStatus() != null) {
            existing.setStatus(payload.getStatus());
        }
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        employeeCompMapper.updateById(existing);
        guardService.writeAuditLog("hr_employee_comp", id, "UPDATE", snapshot, existing);
    }

    // ==================== 调薪变更 ====================

    public PageResult<HrCompChangeVO> pageCompChanges(HrCompCommonQueryDTO query) {
        Long tenantId = guardService.currentTenantId();
        int pageNum = query != null && query.getPageNum() != null && query.getPageNum() > 0 ? query.getPageNum() : 1;
        int pageSize = query != null && query.getPageSize() != null && query.getPageSize() > 0 ? Math.min(query.getPageSize(), 200) : 20;

        String scopeMode = resolveScopeMode();
        Long currentUserId = UserContext.getUserId();
        List<Long> deptIds = UserContext.getDsDeptIds();

        IPage<HrCompChange> page = compChangeMapper.selectCompChangePage(
                new Page<>(pageNum, pageSize),
                tenantId,
                query == null ? null : query.getEmployeeId(),
                query == null ? null : query.getStatus(),
                query == null ? null : query.getKeyword(),
                scopeMode,
                currentUserId,
                deptIds);
        List<HrCompChange> records = page.getRecords();
        Map<Long, HrEmployee> employeeMap = loadEmployeeMap(
                records.stream().map(HrCompChange::getEmployeeId).filter(Objects::nonNull).collect(Collectors.toSet()));
        List<HrCompChangeVO> items = records.stream()
                .map(row -> toCompChangeVO(row, employeeMap.get(row.getEmployeeId())))
                .map(vo -> guardService.maskIfNotPrivileged(vo, HrCompChangeVO.class))
                .toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createCompChange(HrCompChangePayload payload) {
        guardService.assertSensitiveCompWriteAllowed("hr_comp_change");
        if (payload == null || payload.getEmployeeId() == null) {
            throw new HrBusinessException("INVALID_COMP_CHANGE", "调薪员工不能为空");
        }
        if (StringUtils.hasText(payload.getSourceBizType()) || StringUtils.hasText(payload.getSourceBizId())) {
            String code = "HR_OVERTIME".equals(payload.getSourceBizType())
                    ? "OVERTIME_SOURCE_IMMUTABLE" : "AUTOMATIC_SOURCE_IMMUTABLE";
            throw new HrBusinessException(code, "自动工资变动不能被普通调薪入口创建");
        }
        LocalDateTime now = LocalDateTime.now();
        String userName = guardService.currentUserName();
        HrCompChange entity = new HrCompChange();
        entity.setTenantId(guardService.currentTenantId());
        entity.setChangeNo(StringUtils.hasText(payload.getChangeNo())
                ? payload.getChangeNo().trim()
                : "CMP" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT));
        entity.setEmployeeId(payload.getEmployeeId());
        entity.setChangeType(StringUtils.hasText(payload.getChangeType()) ? payload.getChangeType() : "ADJUST");
        entity.setSalaryComponentId(payload.getSalaryComponentId());
        entity.setPayrollPeriodId(payload.getPayrollPeriodId());
        entity.setBeforeTotal(payload.getBeforeTotal());
        entity.setAfterTotal(payload.getAfterTotal());
        entity.setChangeAmount(payload.getChangeAmount());
        entity.setEffectiveDate(payload.getEffectiveDate());
        entity.setReason(payload.getReason());
        entity.setStatus("DRAFT");
        entity.setDeleted(0);
        entity.setVersion(0);
        entity.setCreateBy(userName);
        entity.setUpdateBy(userName);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        compChangeMapper.insert(entity);
        guardService.writeAuditLog("hr_comp_change", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeCompChangeStatus(Long id, String action) {
        guardService.assertSensitiveCompWriteAllowed("hr_comp_change");
        HrCompChange existing = requireCompChange(id);
        if (SYSTEM_COMP_CHANGE_SOURCES.contains(Objects.toString(existing.getSourceBizType(), ""))) {
            String code = "HR_OVERTIME".equals(existing.getSourceBizType())
                    ? "OVERTIME_SOURCE_IMMUTABLE" : "AUTOMATIC_SOURCE_IMMUTABLE";
            throw new HrBusinessException(code, "自动工资变动不能被普通改状态入口改写");
        }
        String normalizedAction = action == null ? "" : action.trim().toLowerCase(Locale.ROOT);
        if ("approve".equals(normalizedAction) || "reject".equals(normalizedAction)) {
            throw new HrBusinessException("WORKFLOW_APPROVAL_REQUIRED", "调薪变更审批必须经由工作流审批流转，禁止直调绕过");
        }
        HrCompChange snapshot = copyCompChange(existing);
        if ("submit".equals(normalizedAction)) {
            if (!"DRAFT".equals(existing.getStatus()) && !"REJECTED".equals(existing.getStatus())) {
                throw new HrBusinessException("INVALID_COMP_CHANGE_STATE", "仅草稿或已驳回调薪单可提交审批");
            }
            HrEmployee employee = existing.getEmployeeId() == null ? null : employeeMapper.selectById(existing.getEmployeeId());
            Long startUserId = (employee != null && employee.getUserId() != null)
                    ? employee.getUserId() : UserContext.getUserId();
            Map<String, Object> variables = new LinkedHashMap<>();
            variables.put("employeeId", existing.getEmployeeId());
            variables.put("changeType", existing.getChangeType());
            variables.put("effectiveDate", existing.getEffectiveDate() == null ? "" : existing.getEffectiveDate().toString());
            String token = workflowBridgeService.submitApproval(
                    "HR_COMP_CHANGE",
                    existing.getId(),
                    existing.getChangeNo(),
                    "hr_comp_change",
                    "调薪变更审批-" + existing.getChangeNo(),
                    startUserId,
                    variables);
            existing.setStatus("APPROVING");
            existing.setProcessInstanceId(token);
            existing.setUpdateBy(guardService.currentUserName());
            existing.setUpdateTime(LocalDateTime.now());
            compChangeMapper.updateById(existing);
            guardService.writeAuditLog("hr_comp_change", id, "SUBMIT", snapshot, existing);
            return;
        }
        if ("cancel".equals(normalizedAction)) {
            if ("EFFECTIVE".equals(existing.getStatus()) || "CANCELLED".equals(existing.getStatus())) {
                throw new HrBusinessException("INVALID_COMP_CHANGE_STATE", "当前状态不可撤回调薪单");
            }
            if ("APPROVING".equals(existing.getStatus())) {
                workflowBridgeService.cancelApproval("HR_COMP_CHANGE", existing.getId(),
                        existing.getProcessInstanceId(), "调薪变更单已撤回");
            }
            existing.setStatus("CANCELLED");
            existing.setUpdateBy(guardService.currentUserName());
            existing.setUpdateTime(LocalDateTime.now());
            compChangeMapper.updateById(existing);
            guardService.writeAuditLog("hr_comp_change", id, "CANCEL", snapshot, existing);
            return;
        }
        if ("effective".equals(normalizedAction)) {
            if (!"APPROVED".equals(existing.getStatus())) {
                throw new HrBusinessException("INVALID_COMP_CHANGE_STATE", "仅已审批通过的调薪单可执行生效");
            }
            LocalDateTime now = LocalDateTime.now();
            String operator = guardService.currentUserName();
            existing.setStatus("EFFECTIVE");
            existing.setUpdateBy(operator);
            existing.setUpdateTime(now);
            compChangeMapper.updateById(existing);
            materializeEffectiveEmployeeComp(existing, operator, now);
            performanceSalaryAdjustmentMapper.updateStatusByCompChangeId(
                    guardService.currentTenantId(), existing.getId(), "EFFECTIVE", now);
            guardService.writeAuditLog("hr_comp_change", id, "EFFECTIVE", snapshot, existing);
            return;
        }
        throw new HrBusinessException("UNSUPPORTED_ACTION", "不支持的调薪变更动作：" + action);
    }

    private void materializeEffectiveEmployeeComp(HrCompChange compChange, String operator, LocalDateTime now) {
        String changeType = compChange.getChangeType() == null
                ? "" : compChange.getChangeType().trim().toUpperCase(Locale.ROOT);
        if (!BASE_SALARY_CHANGE_TYPES.contains(changeType)
                || compChange.getEmployeeId() == null
                || compChange.getAfterTotal() == null
                || compChange.getAfterTotal().signum() < 0) {
            return;
        }
        Long tenantId = guardService.currentTenantId();
        LocalDate effectiveDate = compChange.getEffectiveDate() != null ? compChange.getEffectiveDate() : LocalDate.now();
        List<HrEmployeeComp> activeRows = employeeCompMapper.selectEffectiveActiveTopN(
                tenantId, compChange.getEmployeeId(), effectiveDate, 1);
        HrEmployeeComp base = activeRows.isEmpty()
                ? employeeCompMapper.selectLatestByEmployee(compChange.getEmployeeId())
                : activeRows.get(0);
        if (base == null || base.getStructureId() == null) {
            return;
        }
        BigDecimal afterTotal = compChange.getAfterTotal().setScale(2, RoundingMode.HALF_UP);
        Map<String, Object> nextValues = scaleComponentValues(base.getComponentValues(), base.getTotalSalary(), afterTotal);

        HrEmployeeComp nextComp = new HrEmployeeComp();
        nextComp.setTenantId(tenantId);
        nextComp.setEmployeeId(compChange.getEmployeeId());
        nextComp.setStructureId(base.getStructureId());
        nextComp.setGradeId(base.getGradeId());
        nextComp.setComponentValues(nextValues);
        nextComp.setTotalSalary(afterTotal);
        nextComp.setEffectiveDate(effectiveDate);
        nextComp.setStatus("ACTIVE");
        nextComp.setDeleted(0);
        nextComp.setVersion(0);
        nextComp.setCreateBy(operator);
        nextComp.setUpdateBy(operator);
        nextComp.setCreateTime(now);
        nextComp.setUpdateTime(now);
        employeeCompMapper.insert(nextComp);
        guardService.writeAuditLog("hr_employee_comp", nextComp.getId(), "EFFECTIVE_FROM_COMP_CHANGE", base, nextComp);
    }

    private Map<String, Object> scaleComponentValues(Map<String, Object> currentValues,
                                                     BigDecimal beforeTotal,
                                                     BigDecimal afterTotal) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (currentValues == null || currentValues.isEmpty()) {
            result.put("base_salary", afterTotal);
            return result;
        }
        if (beforeTotal == null || beforeTotal.signum() <= 0) {
            result.putAll(currentValues);
            return result;
        }
        BigDecimal remaining = afterTotal;
        List<Map.Entry<String, Object>> entries = new java.util.ArrayList<>(currentValues.entrySet());
        String lastNumericKey = null;
        for (Map.Entry<String, Object> entry : entries) {
            BigDecimal numeric = tryParseDecimal(entry.getValue());
            if (numeric != null) {
                lastNumericKey = entry.getKey();
            }
        }
        for (Map.Entry<String, Object> entry : entries) {
            BigDecimal numeric = tryParseDecimal(entry.getValue());
            if (numeric == null) {
                result.put(entry.getKey(), entry.getValue());
            } else if (Objects.equals(entry.getKey(), lastNumericKey)) {
                result.put(entry.getKey(), remaining.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
            } else {
                BigDecimal scaled = numeric.multiply(afterTotal)
                        .divide(beforeTotal, 2, RoundingMode.HALF_UP);
                result.put(entry.getKey(), scaled);
                remaining = remaining.subtract(scaled);
            }
        }
        return result;
    }

    private BigDecimal tryParseDecimal(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof BigDecimal decimal) {
            return decimal;
        }
        if (raw instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        try {
            return new BigDecimal(String.valueOf(raw).trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    // ==================== 社保福利方案与员工福利 ====================

    public List<HrBenefitSchemeVO> listBenefitSchemes(HrCompCommonQueryDTO query) {
        Long tenantId = guardService.currentTenantId();
        Integer status = parseInteger(query == null ? null : query.getStatus());
        String keyword = query == null ? null : query.getKeyword();
        return benefitSchemeMapper.selectSchemeList(tenantId, keyword, status).stream()
                .map(this::toBenefitSchemeVO)
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createBenefitScheme(HrBenefitSchemePayload payload) {
        if (payload == null || !StringUtils.hasText(payload.getSchemeCode()) || !StringUtils.hasText(payload.getSchemeName())) {
            throw new HrBusinessException("INVALID_BENEFIT_SCHEME", "福利方案编码和名称不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        HrBenefitScheme entity = new HrBenefitScheme();
        entity.setTenantId(guardService.currentTenantId());
        entity.setSchemeCode(payload.getSchemeCode().trim());
        entity.setSchemeName(payload.getSchemeName().trim());
        entity.setCity(payload.getCity());
        entity.setEffectiveDate(payload.getEffectiveDate());
        entity.setStatus(payload.getStatus() == null ? 1 : payload.getStatus());
        entity.setBenefitConfig(payload.getBenefitConfig());
        entity.setVersion(0);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        benefitSchemeMapper.insert(entity);
        guardService.writeAuditLog("hr_benefit_scheme", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateBenefitScheme(Long id, HrBenefitSchemePayload payload) {
        HrBenefitScheme existing = requireBenefitScheme(id);
        HrBenefitScheme snapshot = copyBenefitScheme(existing);
        if (payload.getSchemeCode() != null) {
            existing.setSchemeCode(payload.getSchemeCode().trim());
        }
        if (payload.getSchemeName() != null) {
            existing.setSchemeName(payload.getSchemeName().trim());
        }
        if (payload.getCity() != null) {
            existing.setCity(payload.getCity());
        }
        if (payload.getEffectiveDate() != null) {
            existing.setEffectiveDate(payload.getEffectiveDate());
        }
        if (payload.getStatus() != null) {
            existing.setStatus(payload.getStatus());
        }
        if (payload.getBenefitConfig() != null) {
            existing.setBenefitConfig(payload.getBenefitConfig());
        }
        existing.setUpdateTime(LocalDateTime.now());
        benefitSchemeMapper.updateById(existing);
        guardService.writeAuditLog("hr_benefit_scheme", id, "UPDATE", snapshot, existing);
    }

    public List<HrEmployeeBenefitVO> listEmployeeBenefits(HrCompCommonQueryDTO query) {
        Long tenantId = guardService.currentTenantId();
        return employeeBenefitMapper.selectEmployeeBenefitList(
                        tenantId,
                        query == null ? null : query.getEmployeeId(),
                        query == null ? null : query.getStatus()).stream()
                .map(this::toEmployeeBenefitVO)
                .map(vo -> guardService.maskIfNotPrivileged(vo, HrEmployeeBenefitVO.class))
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createEmployeeBenefit(HrEmployeeBenefitPayload payload) {
        guardService.assertSensitiveCompWriteAllowed("hr_employee_benefit");
        if (payload == null || payload.getEmployeeId() == null || payload.getSchemeId() == null) {
            throw new HrBusinessException("INVALID_EMPLOYEE_BENEFIT", "员工和福利方案不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String userName = guardService.currentUserName();
        HrEmployeeBenefit entity = new HrEmployeeBenefit();
        entity.setTenantId(guardService.currentTenantId());
        entity.setEmployeeId(payload.getEmployeeId());
        entity.setSchemeId(payload.getSchemeId());
        entity.setBaseAmount(payload.getBaseAmount());
        entity.setEffectiveDate(payload.getEffectiveDate());
        entity.setStatus(StringUtils.hasText(payload.getStatus()) ? payload.getStatus() : "ACTIVE");
        entity.setDeleted(0);
        entity.setVersion(0);
        entity.setCreateBy(userName);
        entity.setUpdateBy(userName);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        employeeBenefitMapper.insert(entity);
        guardService.writeAuditLog("hr_employee_benefit", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    // ==================== 个税档案与扣除查询 ====================

    public List<HrTaxProfileVO> listTaxProfiles(HrCompCommonQueryDTO query) {
        Long tenantId = guardService.currentTenantId();
        return taxProfileMapper.selectTaxProfileList(
                        tenantId,
                        query == null ? null : query.getEmployeeId(),
                        query == null ? null : query.getStatus()).stream()
                .map(this::toTaxProfileVO)
                .map(vo -> guardService.maskIfNotPrivileged(vo, HrTaxProfileVO.class))
                .toList();
    }

    public List<HrTaxDeductionVO> listTaxDeductions(HrCompCommonQueryDTO query) {
        Long tenantId = guardService.currentTenantId();
        return taxDeductionMapper.selectTaxDeductionList(
                        tenantId,
                        query == null ? null : query.getEmployeeId(),
                        query == null ? null : query.getStatus()).stream()
                .map(this::toTaxDeductionVO)
                .map(vo -> guardService.maskIfNotPrivileged(vo, HrTaxDeductionVO.class))
                .toList();
    }

    // ==================== 内部工具方法 ====================

    private void applyCompGradeAutoFill(HrEmployeeComp entity) {
        if (entity.getEmployeeId() == null
                || (entity.getGradeId() != null && entity.getTotalSalaryText() != null)) {
            return;
        }
        Long tenantId = guardService.currentTenantId();
        HrEmployee employee = employeeMapper.selectById(entity.getEmployeeId());
        if (employee == null || !Objects.equals(employee.getTenantId(), tenantId)
                || Objects.equals(employee.getDeleted(), 1) || employee.getPositionId() == null) {
            return;
        }
        HrPosition position = positionMapper.selectById(employee.getPositionId());
        if (position == null || !Objects.equals(position.getTenantId(), tenantId) || position.getLevelId() == null) {
            return;
        }
        HrCompGrade grade = gradeMapper.selectFirstActiveByLevelId(tenantId, position.getLevelId());
        if (grade == null) {
            return;
        }
        if (entity.getGradeId() == null) {
            entity.setGradeId(grade.getId());
        }
        if (entity.getTotalSalaryText() == null) {
            entity.setTotalSalaryText(grade.getMidSalaryText());
        }
    }

    private String resolveScopeMode() {
        if (guardService.isPrivilegedUser()) {
            return "ALL";
        }
        Integer dsType = UserContext.getDsType();
        if (dsType == null || dsType == 0) {
            return "ALL";
        }
        if (dsType == 4) {
            return "SELF";
        }
        return "DEPT";
    }

    private Map<Long, HrEmployee> loadEmployeeMap(Set<Long> employeeIds) {
        if (employeeIds == null || employeeIds.isEmpty()) {
            return Map.of();
        }
        return employeeMapper.selectBatchIds(employeeIds).stream()
                .collect(Collectors.toMap(HrEmployee::getId, Function.identity(), (left, right) -> left));
    }

    private Map<Long, HrCompStructure> loadStructureMap(Set<Long> structureIds) {
        if (structureIds == null || structureIds.isEmpty()) {
            return Map.of();
        }
        return structureMapper.selectBatchIds(structureIds).stream()
                .collect(Collectors.toMap(HrCompStructure::getId, Function.identity(), (left, right) -> left));
    }

    private HrCompComponent requireComponent(Long id) {
        HrCompComponent row = id == null ? null : componentMapper.selectById(id);
        if (row == null || !Objects.equals(row.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("COMP_COMPONENT_NOT_FOUND", "薪酬项不存在");
        }
        return row;
    }

    private HrCompStructure requireStructure(Long id) {
        HrCompStructure row = id == null ? null : structureMapper.selectById(id);
        if (row == null || !Objects.equals(row.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("COMP_STRUCTURE_NOT_FOUND", "薪酬结构不存在");
        }
        return row;
    }

    private HrCompGrade requireGrade(Long id) {
        HrCompGrade row = id == null ? null : gradeMapper.selectById(id);
        if (row == null || !Objects.equals(row.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("COMP_GRADE_NOT_FOUND", "薪级不存在");
        }
        return row;
    }

    private HrEmployeeComp requireEmployeeComp(Long id) {
        HrEmployeeComp row = id == null ? null : employeeCompMapper.selectById(id);
        if (row == null || Objects.equals(row.getDeleted(), 1)
                || !Objects.equals(row.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("EMPLOYEE_COMP_NOT_FOUND", "员工薪酬记录不存在");
        }
        return row;
    }

    private HrCompChange requireCompChange(Long id) {
        HrCompChange row = id == null ? null : compChangeMapper.selectById(id);
        if (row == null || Objects.equals(row.getDeleted(), 1)
                || !Objects.equals(row.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("COMP_CHANGE_NOT_FOUND", "调薪变更单不存在");
        }
        return row;
    }

    private HrBenefitScheme requireBenefitScheme(Long id) {
        HrBenefitScheme row = id == null ? null : benefitSchemeMapper.selectById(id);
        if (row == null || !Objects.equals(row.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("BENEFIT_SCHEME_NOT_FOUND", "福利方案不存在");
        }
        return row;
    }

    private Integer parseInteger(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private HrCompComponentVO toComponentVO(HrCompComponent entity) {
        HrCompComponentVO vo = new HrCompComponentVO();
        vo.setId(entity.getId());
        vo.setComponentCode(entity.getComponentCode());
        vo.setComponentName(entity.getComponentName());
        vo.setComponentType(entity.getComponentType());
        vo.setCategory(entity.getCategory());
        vo.setTaxable(entity.getTaxable());
        vo.setSortOrder(entity.getSortOrder());
        vo.setStatus(entity.getStatus());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    public HrCompStructureVO toStructureVO(HrCompStructure entity) {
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

    private HrCompGradeVO toGradeVO(HrCompGrade entity) {
        HrCompGradeVO vo = new HrCompGradeVO();
        vo.setId(entity.getId());
        vo.setGradeCode(entity.getGradeCode());
        vo.setGradeName(entity.getGradeName());
        vo.setLevelId(entity.getLevelId());
        vo.setMinSalary(entity.getMinSalary());
        vo.setMidSalary(entity.getMidSalary());
        vo.setMaxSalary(entity.getMaxSalary());
        vo.setCurrency(entity.getCurrency());
        vo.setStatus(entity.getStatus());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private HrEmployeeCompVO toEmployeeCompVO(HrEmployeeComp entity, HrEmployee employee, HrCompStructure structure) {
        HrEmployeeCompVO vo = new HrEmployeeCompVO();
        vo.setId(entity.getId());
        vo.setEmployeeId(entity.getEmployeeId());
        if (employee != null) {
            vo.setEmployeeNo(employee.getEmployeeNo());
            vo.setEmployeeName(employee.getName());
        }
        vo.setStructureId(entity.getStructureId());
        if (structure != null) {
            vo.setStructureName(structure.getStructureName());
        }
        vo.setGradeId(entity.getGradeId());
        vo.setComponentValues(entity.getComponentValues());
        vo.setTotalSalary(entity.getTotalSalary());
        vo.setEffectiveDate(entity.getEffectiveDate());
        vo.setStatus(entity.getStatus());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private HrCompChangeVO toCompChangeVO(HrCompChange entity, HrEmployee employee) {
        HrCompChangeVO vo = new HrCompChangeVO();
        vo.setId(entity.getId());
        vo.setTenantId(entity.getTenantId());
        vo.setChangeNo(entity.getChangeNo());
        vo.setEmployeeId(entity.getEmployeeId());
        if (employee != null) {
            vo.setUserId(employee.getUserId());
            vo.setDeptId(employee.getDeptId());
            vo.setEmployeeNo(employee.getEmployeeNo());
            vo.setEmployeeName(employee.getName());
        }
        vo.setChangeType(entity.getChangeType());
        vo.setBeforeTotal(entity.getBeforeTotal());
        vo.setAfterTotal(entity.getAfterTotal());
        vo.setChangeAmount(entity.getChangeAmount());
        vo.setEffectiveDate(entity.getEffectiveDate());
        vo.setReason(entity.getReason());
        vo.setStatus(entity.getStatus());
        vo.setProcessInstanceId(entity.getProcessInstanceId());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private HrBenefitSchemeVO toBenefitSchemeVO(HrBenefitScheme entity) {
        HrBenefitSchemeVO vo = new HrBenefitSchemeVO();
        vo.setId(entity.getId());
        vo.setSchemeCode(entity.getSchemeCode());
        vo.setSchemeName(entity.getSchemeName());
        vo.setCity(entity.getCity());
        vo.setEffectiveDate(entity.getEffectiveDate());
        vo.setStatus(entity.getStatus());
        vo.setBenefitConfig(entity.getBenefitConfig());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private HrEmployeeBenefitVO toEmployeeBenefitVO(HrEmployeeBenefit entity) {
        HrEmployeeBenefitVO vo = new HrEmployeeBenefitVO();
        vo.setId(entity.getId());
        vo.setEmployeeId(entity.getEmployeeId());
        vo.setSchemeId(entity.getSchemeId());
        vo.setBaseAmount(entity.getBaseAmount());
        vo.setEffectiveDate(entity.getEffectiveDate());
        vo.setStatus(entity.getStatus());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private HrTaxProfileVO toTaxProfileVO(HrTaxProfile entity) {
        HrTaxProfileVO vo = new HrTaxProfileVO();
        vo.setId(entity.getId());
        vo.setEmployeeId(entity.getEmployeeId());
        vo.setTaxSlabId(entity.getTaxSlabId());
        vo.setTaxResidenceCity(entity.getTaxResidenceCity());
        vo.setThreshold(entity.getThreshold());
        vo.setTaxConfig(entity.getTaxConfig());
        vo.setStatus(entity.getStatus());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    public HrTaxDeductionVO toTaxDeductionVO(HrTaxDeduction entity) {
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

    private HrCompComponent copyComponent(HrCompComponent src) {
        HrCompComponent copy = new HrCompComponent();
        copy.setId(src.getId());
        copy.setComponentCode(src.getComponentCode());
        copy.setComponentName(src.getComponentName());
        copy.setComponentType(src.getComponentType());
        copy.setCategory(src.getCategory());
        copy.setTaxable(src.getTaxable());
        copy.setSortOrder(src.getSortOrder());
        copy.setStatus(src.getStatus());
        return copy;
    }

    private HrCompStructure copyStructure(HrCompStructure src) {
        HrCompStructure copy = new HrCompStructure();
        copy.setId(src.getId());
        copy.setStructureCode(src.getStructureCode());
        copy.setStructureName(src.getStructureName());
        copy.setDescription(src.getDescription());
        copy.setStatus(src.getStatus());
        copy.setComponentConfig(src.getComponentConfig());
        return copy;
    }

    private HrEmployeeComp copyEmployeeComp(HrEmployeeComp src) {
        HrEmployeeComp copy = new HrEmployeeComp();
        copy.setId(src.getId());
        copy.setEmployeeId(src.getEmployeeId());
        copy.setStructureId(src.getStructureId());
        copy.setGradeId(src.getGradeId());
        copy.setTotalSalaryText(src.getTotalSalaryText());
        copy.setEffectiveDate(src.getEffectiveDate());
        copy.setStatus(src.getStatus());
        return copy;
    }

    private HrCompChange copyCompChange(HrCompChange src) {
        HrCompChange copy = new HrCompChange();
        copy.setId(src.getId());
        copy.setChangeNo(src.getChangeNo());
        copy.setEmployeeId(src.getEmployeeId());
        copy.setStatus(src.getStatus());
        copy.setProcessInstanceId(src.getProcessInstanceId());
        return copy;
    }

    private HrBenefitScheme copyBenefitScheme(HrBenefitScheme src) {
        HrBenefitScheme copy = new HrBenefitScheme();
        copy.setId(src.getId());
        copy.setSchemeCode(src.getSchemeCode());
        copy.setSchemeName(src.getSchemeName());
        copy.setCity(src.getCity());
        copy.setEffectiveDate(src.getEffectiveDate());
        copy.setStatus(src.getStatus());
        return copy;
    }
}
