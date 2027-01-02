package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.OaBudgetAdjustment;
import com.cloudflow.oa.domain.OaBudgetLedger;
import com.cloudflow.oa.domain.OaBudgetLine;
import com.cloudflow.oa.domain.OaBudgetPlan;
import com.cloudflow.oa.domain.OaBudgetSubject;
import com.cloudflow.oa.domain.dto.BusinessRuleDTO;
import com.cloudflow.oa.domain.dto.BusinessRuleHitRecordDTO;
import com.cloudflow.oa.domain.vo.BudgetExecutionSummaryVO;
import com.cloudflow.oa.domain.vo.BudgetLineVO;
import com.cloudflow.oa.domain.vo.BudgetPlanVO;
import com.cloudflow.oa.mapper.OaBudgetAdjustmentMapper;
import com.cloudflow.oa.mapper.OaBudgetLedgerMapper;
import com.cloudflow.oa.mapper.OaBudgetLineMapper;
import com.cloudflow.oa.mapper.OaBudgetPlanMapper;
import com.cloudflow.oa.mapper.OaBudgetSubjectMapper;
import com.cloudflow.oa.service.BudgetReserveResult;
import com.cloudflow.oa.service.IOaBudgetService;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.service.remote.RemoteBusinessRuleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class OaBudgetServiceImpl extends ServiceImpl<OaBudgetPlanMapper, OaBudgetPlan> implements IOaBudgetService {

    private static final String RULE_WARN = "oa.budget.warn.threshold";
    private static final String RULE_ALERT = "oa.budget.alert.threshold";
    private static final String RULE_BLOCK = "oa.budget.block.threshold";
    private static final String RULE_REQUIRE_SUBJECT = "oa.budget.require.subject";

    private final OaBudgetSubjectMapper budgetSubjectMapper;
    private final OaBudgetAdjustmentMapper budgetAdjustmentMapper;
    private final OaBudgetLineMapper budgetLineMapper;
    private final OaBudgetLedgerMapper budgetLedgerMapper;
    private final RemoteBusinessRuleService remoteBusinessRuleService;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Override
    public PageResult<BudgetPlanVO> queryBudgetPage(OaBudgetPlan query, PageQuery pageQuery) {
        PageResult<OaBudgetPlan> result = PageResult.build(baseMapper.selectPageByDataScope(
                pageQuery.build(), query, DataScopeUtils.listScope("dept_id", "owner_id")));
        List<BudgetPlanVO> items = new ArrayList<>();
        if (result.getItems() != null && !result.getItems().isEmpty()) {
            BigDecimal warn = resolveThresholdRule(RULE_WARN, new BigDecimal("0.80"));
            BigDecimal alert = resolveThresholdRule(RULE_ALERT, new BigDecimal("0.90"));
            BigDecimal block = resolveThresholdRule(RULE_BLOCK, BigDecimal.ONE);
            for (OaBudgetPlan item : result.getItems()) {
                BudgetPlanVO vo = BudgetPlanVO.from(item);
                fillBudgetThresholdStatusInMemory(vo, warn, alert, block);
                items.add(vo);
            }
        }
        return new PageResult<>(items, result.getTotal(), result.getPageNum(), result.getPageSize());
    }

    @Override
    public PageResult<OaBudgetSubject> querySubjectPage(OaBudgetSubject query, PageQuery pageQuery) {
        Page<OaBudgetSubject> page = new Page<>(pageQuery.getPageNum(), pageQuery.getPageSize());
        String subjectName = query == null ? null : query.getSubjectName();
        budgetSubjectMapper.selectSubjectPage(page, subjectName);
        return PageResult.build(page);
    }

    @Override
    public PageResult<OaBudgetAdjustment> queryAdjustmentPage(OaBudgetAdjustment query, PageQuery pageQuery) {
        return PageResult.build(budgetAdjustmentMapper.selectPageByDataScope(
                pageQuery.build(), query, DataScopeUtils.listScope("dept_id", "owner_id")));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createBudget(OaBudgetPlan budgetPlan, List<OaBudgetLine> lines) {
        validateBudget(budgetPlan, lines);
        LocalDateTime now = LocalDateTime.now();
        budgetPlan.setTenantId(resolveTenantId());
        budgetPlan.setBudgetNo(StringUtils.hasText(budgetPlan.getBudgetNo()) ? budgetPlan.getBudgetNo()
                : "YS" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")));
        budgetPlan.setVersionNo(budgetPlan.getVersionNo() == null ? 1 : budgetPlan.getVersionNo());
        budgetPlan.setReservedAmount(BigDecimal.ZERO);
        budgetPlan.setActualAmount(BigDecimal.ZERO);
        budgetPlan.setAvailableAmount(defaultDecimal(budgetPlan.getTotalAmount()));
        budgetPlan.setStatus(StringUtils.hasText(budgetPlan.getStatus()) ? budgetPlan.getStatus() : "DRAFT");
        budgetPlan.setCreateBy(resolveUserName());
        budgetPlan.setCreateTime(now);
        budgetPlan.setUpdateBy(resolveUserName());
        budgetPlan.setUpdateTime(now);
        budgetPlan.setDeleted(0);
        boolean saved = save(budgetPlan);
        if (!saved) {
            return false;
        }
        replaceLines(budgetPlan, lines);
        refreshBudgetComputedAmounts(budgetPlan.getBudgetId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新预算")
    public boolean updateBudget(OaBudgetPlan budgetPlan, List<OaBudgetLine> lines) {
        if (budgetPlan == null || budgetPlan.getBudgetId() == null) {
            throw new IllegalArgumentException("预算ID不能为空");
        }
        OaBudgetPlan persisted = requireBudget(budgetPlan.getBudgetId());
        if (!List.of("DRAFT", "REJECTED").contains(persisted.getStatus())) {
            throw new IllegalArgumentException("当前预算状态不允许编辑");
        }
        validateBudget(budgetPlan, lines);
        budgetPlan.setTenantId(persisted.getTenantId());
        budgetPlan.setBudgetNo(StringUtils.hasText(budgetPlan.getBudgetNo()) ? budgetPlan.getBudgetNo() : persisted.getBudgetNo());
        budgetPlan.setInstanceId(persisted.getInstanceId());
        budgetPlan.setReservedAmount(persisted.getReservedAmount());
        budgetPlan.setActualAmount(persisted.getActualAmount());
        budgetPlan.setAvailableAmount(persisted.getAvailableAmount());
        budgetPlan.setVersionNo(persisted.getVersionNo());
        budgetPlan.setStatus(persisted.getStatus());
        budgetPlan.setDeleted(persisted.getDeleted());
        budgetPlan.setCreateBy(persisted.getCreateBy());
        budgetPlan.setCreateTime(persisted.getCreateTime());
        budgetPlan.setUpdateBy(resolveUserName());
        budgetPlan.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(budgetPlan);
        if (!updated) {
            return false;
        }
        replaceLines(budgetPlan, lines);
        refreshBudgetComputedAmounts(budgetPlan.getBudgetId());
        return true;
    }

    @Override
    public BudgetPlanVO getBudgetDetail(Long budgetId) {
        OaBudgetPlan budget = requireBudget(budgetId);
        BudgetPlanVO vo = BudgetPlanVO.from(budget);
        vo.setLines(listLines(budgetId).stream().map(BudgetLineVO::from).toList());
        fillBudgetThresholdStatusInMemory(
                vo,
                resolveThresholdRule(RULE_WARN, new BigDecimal("0.80")),
                resolveThresholdRule(RULE_ALERT, new BigDecimal("0.90")),
                resolveThresholdRule(RULE_BLOCK, BigDecimal.ONE));
        return vo;
    }

    @Override
    public boolean createSubject(OaBudgetSubject subject) {
        if (subject == null || !StringUtils.hasText(subject.getSubjectCode()) || !StringUtils.hasText(subject.getSubjectName())) {
            throw new IllegalArgumentException("预算科目编码和名称不能为空");
        }
        subject.setTenantId(resolveTenantId());
        subject.setEnabled(subject.getEnabled() == null ? 1 : subject.getEnabled());
        subject.setDeleted(0);
        subject.setCreateBy(resolveUserName());
        subject.setCreateTime(LocalDateTime.now());
        subject.setUpdateBy(resolveUserName());
        subject.setUpdateTime(LocalDateTime.now());
        return budgetSubjectMapper.insert(subject) > 0;
    }

    @Override
    @Audit(name = "更新预算科目")
    public boolean updateSubject(OaBudgetSubject subject) {
        if (subject == null || subject.getSubjectId() == null) {
            throw new IllegalArgumentException("预算科目ID不能为空");
        }
        subject.setUpdateBy(resolveUserName());
        subject.setUpdateTime(LocalDateTime.now());
        return budgetSubjectMapper.updateById(subject) > 0;
    }

    @Override
    public boolean createAdjustment(OaBudgetAdjustment adjustment) {
        if (adjustment == null || adjustment.getBudgetId() == null || adjustment.getChangeAmount() == null) {
            throw new IllegalArgumentException("预算调整信息不完整");
        }
        OaBudgetPlan budget = requireBudget(adjustment.getBudgetId());
        LocalDateTime now = LocalDateTime.now();
        adjustment.setTenantId(resolveTenantId());
        adjustment.setBudgetNo(StringUtils.hasText(adjustment.getBudgetNo()) ? adjustment.getBudgetNo() : budget.getBudgetNo());
        adjustment.setAdjustmentNo(StringUtils.hasText(adjustment.getAdjustmentNo()) ? adjustment.getAdjustmentNo()
                : "TZ" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")));
        adjustment.setStatus(StringUtils.hasText(adjustment.getStatus()) ? adjustment.getStatus() : "DRAFT");
        adjustment.setDeleted(0);
        adjustment.setCreateBy(resolveUserName());
        adjustment.setCreateTime(now);
        adjustment.setUpdateBy(resolveUserName());
        adjustment.setUpdateTime(now);
        return budgetAdjustmentMapper.insert(adjustment) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean submitBudget(Long budgetId) {
        OaBudgetPlan budget = requireBudget(budgetId);
        if (!List.of("DRAFT", "REJECTED").contains(budget.getStatus())) {
            throw new IllegalArgumentException("只有草稿或已驳回预算可以提交");
        }
        Map<String, Object> variables = new HashMap<>();
        variables.put("budgetId", budget.getBudgetId());
        variables.put("budgetNo", budget.getBudgetNo());
        variables.put("budgetName", budget.getBudgetName());
        variables.put("targetType", budget.getTargetType());
        variables.put("targetName", budget.getTargetName());
        variables.put("totalAmount", budget.getTotalAmount());
        String reservation = oaWorkflowBridgeService.submitApproval(
                OaBusinessTypes.BUDGET_PLAN,
                budget.getBudgetId(),
                budget.getBudgetNo(),
                "budget_plan_approval",
                variables);
        budget.setStatus("APPROVING");
        budget.setInstanceId(reservation);
        budget.setUpdateBy(resolveUserName());
        budget.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(budget);
        if (!updated) {
            throw new IllegalStateException("预算提交失败，记录可能已被修改: " + budgetId);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean submitAdjustment(Long adjustmentId) {
        OaBudgetAdjustment adjustment = budgetAdjustmentMapper.selectById(adjustmentId);
        if (adjustment == null || !Integer.valueOf(0).equals(adjustment.getDeleted())) {
            throw new IllegalArgumentException("预算调整不存在");
        }
        if (!List.of("DRAFT", "REJECTED").contains(adjustment.getStatus())) {
            throw new IllegalArgumentException("只有草稿或已驳回预算调整可以提交");
        }
        OaBudgetPlan budget = adjustment.getBudgetId() == null ? null : getById(adjustment.getBudgetId());
        Map<String, Object> variables = new HashMap<>();
        variables.put("adjustmentId", adjustment.getAdjustmentId());
        variables.put("adjustmentNo", adjustment.getAdjustmentNo());
        variables.put("budgetId", adjustment.getBudgetId());
        variables.put("budgetNo", adjustment.getBudgetNo());
        variables.put("budgetName", budget == null ? null : budget.getBudgetName());
        variables.put("changeAmount", adjustment.getChangeAmount());
        variables.put("subjectCode", adjustment.getSubjectCode());
        variables.put("subjectName", adjustment.getSubjectName());
        String reservation = oaWorkflowBridgeService.submitApproval(
                OaBusinessTypes.BUDGET_ADJUSTMENT,
                adjustment.getAdjustmentId(),
                adjustment.getAdjustmentNo(),
                "budget_adjustment_approval",
                variables);
        adjustment.setStatus("APPROVING");
        adjustment.setInstanceId(reservation);
        adjustment.setUpdateBy(resolveUserName());
        adjustment.setUpdateTime(LocalDateTime.now());
        int updated = budgetAdjustmentMapper.updateById(adjustment);
        if (updated <= 0) {
            throw new IllegalStateException("预算调整提交失败，记录可能已被修改: " + adjustmentId);
        }
        return true;
    }

    @Override
    public PageResult<OaBudgetLedger> queryLedgerPage(OaBudgetLedger query, PageQuery pageQuery) {
        return PageResult.build(budgetLedgerMapper.selectPageByDataScope(
                pageQuery.build(), query, DataScopeUtils.listScope("dept_id", "owner_id")));
    }

    @Override
    public BudgetExecutionSummaryVO getExecutionSummary(Long budgetId, String subjectCode) {
        OaBudgetPlan budget = requireBudget(budgetId);
        BudgetExecutionSummaryVO summary = new BudgetExecutionSummaryVO();
        summary.setBudgetId(budget.getBudgetId());
        summary.setBudgetNo(budget.getBudgetNo());
        summary.setBudgetName(budget.getBudgetName());

        BigDecimal warn = resolveThresholdRule(RULE_WARN, new BigDecimal("0.80"));
        BigDecimal alert = resolveThresholdRule(RULE_ALERT, new BigDecimal("0.90"));
        BigDecimal block = resolveThresholdRule(RULE_BLOCK, BigDecimal.ONE);

        if (StringUtils.hasText(subjectCode)) {
            OaBudgetLine line = requireBudgetLine(budgetId, subjectCode);
            fillSummary(summary, line.getAmount(), line.getReservedAmount(), line.getActualAmount(), line.getAvailableAmount(),
                    defaultRatio(line.getWarningRatio(), warn),
                    defaultRatio(line.getAlertRatio(), alert),
                    defaultRatio(line.getBlockRatio(), block));
            return summary;
        }

        fillSummary(summary, budget.getTotalAmount(), budget.getReservedAmount(), budget.getActualAmount(), budget.getAvailableAmount(),
                warn, alert, block);
        return summary;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reserveBudget(String businessType, Long businessId, String businessNo,
                              Long deptId, String deptName, Long projectId, String projectName,
                              String subjectCode, String subjectName, BigDecimal amount, String remark) {
        applyBudgetOperation("RESERVE", businessType, businessId, businessNo, deptId, deptName, projectId, projectName, subjectCode, subjectName, amount, remark, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BudgetReserveResult reserveBudgetWithFallback(
            String businessType, Long businessId, String businessNo,
            Long deptId, String deptName, Long projectId, String projectName,
            String subjectCode, String subjectName, BigDecimal amount, String remark) {
        try {
            applyBudgetOperation("RESERVE", businessType, businessId, businessNo, deptId, deptName,
                    projectId, projectName, subjectCode, subjectName, amount, remark, false);
            return BudgetReserveResult.accepted();
        } catch (IllegalArgumentException e) {
            String msg = e.getMessage() == null ? "" : e.getMessage();
            if (msg.contains("拦截阈值") || msg.contains("额度不足") || msg.contains("未找到可用预算")) {
                log.warn("预算预占受阻 businessType={} businessId={} amount={} reason={}",
                        businessType, businessId, amount, msg);
                return BudgetReserveResult.rejected(amount, null, msg);
            }
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void releaseBudget(String businessType, Long businessId, String businessNo,
                              Long deptId, String deptName, Long projectId, String projectName,
                              String subjectCode, String subjectName, BigDecimal amount, String remark) {
        applyBudgetOperation("RELEASE", businessType, businessId, businessNo, deptId, deptName, projectId, projectName, subjectCode, subjectName, amount, remark, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void writeoffBudget(String businessType, Long businessId, String businessNo,
                               Long deptId, String deptName, Long projectId, String projectName,
                               String subjectCode, String subjectName, BigDecimal amount, String remark) {
        applyBudgetOperation("WRITEOFF", businessType, businessId, businessNo, deptId, deptName, projectId, projectName, subjectCode, subjectName, amount, remark, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void writeoffBudgetAllowOverrun(String businessType, Long businessId, String businessNo,
                                           Long deptId, String deptName, Long projectId, String projectName,
                                           String subjectCode, String subjectName, BigDecimal amount, String remark) {
        applyBudgetOperation("WRITEOFF", businessType, businessId, businessNo, deptId, deptName, projectId, projectName, subjectCode, subjectName, amount, remark, true);
    }

    private void validateBudget(OaBudgetPlan budgetPlan, List<OaBudgetLine> lines) {
        if (budgetPlan == null) {
            throw new IllegalArgumentException("预算不能为空");
        }
        if (!StringUtils.hasText(budgetPlan.getBudgetName())) {
            throw new IllegalArgumentException("预算名称不能为空");
        }
        if (!StringUtils.hasText(budgetPlan.getTargetType())) {
            throw new IllegalArgumentException("目标类型不能为空");
        }
        if (budgetPlan.getTargetId() == null) {
            throw new IllegalArgumentException("目标对象不能为空");
        }
        if (budgetPlan.getTotalAmount() == null) {
            throw new IllegalArgumentException("预算总额不能为空");
        }
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("预算明细不能为空");
        }
        if (lines.stream().noneMatch(line -> defaultDecimal(line.getAmount()).compareTo(BigDecimal.ZERO) > 0)) {
            throw new IllegalArgumentException("预算明细金额必须大于0");
        }
    }

    private void replaceLines(OaBudgetPlan budgetPlan, List<OaBudgetLine> lines) {
        budgetLineMapper.deleteByBudgetId(budgetPlan.getBudgetId());
        BigDecimal defaultWarn = resolveThresholdRule(RULE_WARN, new BigDecimal("0.80"));
        BigDecimal defaultAlert = resolveThresholdRule(RULE_ALERT, new BigDecimal("0.90"));
        BigDecimal defaultBlock = resolveThresholdRule(RULE_BLOCK, BigDecimal.ONE);
        int sortOrder = 1;
        for (OaBudgetLine line : lines) {
            if (!StringUtils.hasText(line.getSubjectCode()) || !StringUtils.hasText(line.getSubjectName())) {
                continue;
            }
            line.setLineId(null);
            line.setTenantId(budgetPlan.getTenantId());
            line.setBudgetId(budgetPlan.getBudgetId());
            line.setAmount(defaultDecimal(line.getAmount()));
            line.setReservedAmount(BigDecimal.ZERO);
            line.setActualAmount(BigDecimal.ZERO);
            line.setAvailableAmount(line.getAmount());
            line.setWarningRatio(defaultRatio(line.getWarningRatio(), defaultWarn));
            line.setAlertRatio(defaultRatio(line.getAlertRatio(), defaultAlert));
            line.setBlockRatio(defaultRatio(line.getBlockRatio(), defaultBlock));
            line.setSortOrder(line.getSortOrder() == null ? sortOrder++ : line.getSortOrder());
            if (line.getSubjectId() == null) {
                OaBudgetSubject subject = findSubjectByCode(line.getSubjectCode());
                line.setSubjectId(subject == null ? null : subject.getSubjectId());
            }
            budgetLineMapper.insert(line);
        }
    }

    private OaBudgetPlan requireBudget(Long budgetId) {
        OaBudgetPlan budget = baseMapper.selectByIdWithDataScope(
                budgetId, DataScopeUtils.listScope("dept_id", "owner_id"));
        if (budget == null || !Integer.valueOf(0).equals(budget.getDeleted())) {
            throw new IllegalArgumentException("预算不存在");
        }
        return budget;
    }

    private OaBudgetLine requireBudgetLine(Long budgetId, String subjectCode) {
        OaBudgetLine line = budgetLineMapper.selectByBudgetIdAndSubjectCode(budgetId, subjectCode);
        if (line == null) {
            throw new IllegalArgumentException("预算科目不存在: " + subjectCode);
        }
        return line;
    }

    private List<OaBudgetLine> listLines(Long budgetId) {
        return budgetLineMapper.selectByBudgetId(budgetId);
    }

    private void fillBudgetThresholdStatusInMemory(BudgetPlanVO budget, BigDecimal warn, BigDecimal alert, BigDecimal block) {
        if (budget == null) {
            return;
        }
        BigDecimal total = defaultDecimal(budget.getTotalAmount());
        BigDecimal reserved = defaultDecimal(budget.getReservedAmount());
        BigDecimal actual = defaultDecimal(budget.getActualAmount());
        budget.setReservedAmount(reserved);
        budget.setActualAmount(actual);
        if (budget.getAvailableAmount() == null) {
            budget.setAvailableAmount(total.subtract(reserved).subtract(actual));
        }
        BigDecimal ratio = total.compareTo(BigDecimal.ZERO) > 0
                ? actual.add(reserved).divide(total, 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        budget.setThresholdStatus(resolveThresholdStatus(ratio, warn, alert, block));
    }

    private void refreshBudgetComputedAmounts(Long budgetId) {
        OaBudgetPlan budget = getById(budgetId);
        if (budget == null) {
            return;
        }
        List<OaBudgetLine> lines = listLines(budgetId);
        BigDecimal totalAmount = lines.stream().map(OaBudgetLine::getAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal reservedAmount = lines.stream().map(OaBudgetLine::getReservedAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal actualAmount = lines.stream().map(OaBudgetLine::getActualAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal availableAmount = totalAmount.subtract(reservedAmount).subtract(actualAmount);
        baseMapper.updateComputedAmounts(
                budgetId,
                totalAmount,
                reservedAmount,
                actualAmount,
                availableAmount,
                resolveUserName(),
                LocalDateTime.now());
    }

    private void applyBudgetOperation(String operationType, String businessType, Long businessId, String businessNo,
                                      Long deptId, String deptName, Long projectId, String projectName,
                                      String subjectCode, String subjectName, BigDecimal amount, String remark,
                                      boolean allowOverrun) {
        BigDecimal normalizedAmount = defaultDecimal(amount);
        if (normalizedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        List<BudgetTargetContext> targets = new ArrayList<>();
        if (deptId != null) {
            targets.add(new BudgetTargetContext("DEPT", deptId, deptName));
        }
        if (projectId != null) {
            targets.add(new BudgetTargetContext("PROJECT", projectId, projectName));
        }
        if (targets.isEmpty()) {
            return;
        }
        if (!StringUtils.hasText(subjectCode)) {
            if ("RESERVE".equals(operationType) && isRequireSubjectEnabled()) {
                for (BudgetTargetContext target : targets) {
                    if (findEffectiveBudget(target.targetType, target.targetId) != null) {
                        throw new IllegalArgumentException("所属部门或项目已启用刚性科目预算控制，请指定预算科目");
                    }
                }
            }
            return;
        }

        BigDecimal defaultWarn = resolveThresholdRule(RULE_WARN, new BigDecimal("0.80"));
        BigDecimal defaultAlert = resolveThresholdRule(RULE_ALERT, new BigDecimal("0.90"));
        BigDecimal defaultBlock = resolveThresholdRule(RULE_BLOCK, BigDecimal.ONE);

        // 第一阶段：只读预校验全部目标，任一目标不通过则在发生任何写库之前抛出异常，杜绝脏台账或部分扣减
        List<PreparedBudgetOperation> preparedList = new ArrayList<>();
        for (BudgetTargetContext target : targets) {
            OaBudgetPlan budget = findEffectiveBudget(target.targetType, target.targetId);
            if (budget == null) {
                if ("RELEASE".equals(operationType) || ("WRITEOFF".equals(operationType) && allowOverrun)) {
                    log.info("未找到生效预算，跳过预算操作: operationType={}, targetType={}, targetId={}, businessType={}, businessId={}",
                            operationType, target.targetType, target.targetId, businessType, businessId);
                    continue;
                }
                throw new IllegalArgumentException("未找到可用预算: " + target.targetType + " / " + target.targetName);
            }
            if (hasBudgetLedger(budget.getTenantId(), target, operationType, businessType, businessId, subjectCode)) {
                log.info("预算操作已存在，跳过重复处理: operationType={}, businessType={}, businessId={}, targetType={}, targetId={}, subjectCode={}",
                        operationType, businessType, businessId, target.targetType, target.targetId, subjectCode);
                continue;
            }
            if ("RELEASE".equals(operationType)
                    && !hasBudgetLedger(budget.getTenantId(), target, "RESERVE", businessType, businessId, subjectCode)) {
                log.info("未找到对应预算预占记录，跳过预算释放: businessType={}, businessId={}, targetType={}, targetId={}, subjectCode={}",
                        businessType, businessId, target.targetType, target.targetId, subjectCode);
                continue;
            }
            OaBudgetLine line = budgetLineMapper.selectByBudgetIdAndSubjectCode(budget.getBudgetId(), subjectCode);
            if (line == null) {
                if ("WRITEOFF".equals(operationType) && allowOverrun) {
                    log.warn("特批核销时未找到对应预算科目行，跳过该目标: budgetId={}, subjectCode={}, businessType={}, businessId={}",
                            budget.getBudgetId(), subjectCode, businessType, businessId);
                    continue;
                }
                throw new IllegalArgumentException("预算科目不存在: " + subjectCode);
            }
            if ("RESERVE".equals(operationType)) {
                validateReserveBeforeWrite(line, businessType, businessId, subjectCode, normalizedAmount, defaultBlock);
            }
            preparedList.add(new PreparedBudgetOperation(target, budget, line));
        }

        // 第二阶段：全部目标只读校验通过后，再执行落库操作
        for (PreparedBudgetOperation prepared : preparedList) {
            applySingleTargetOperation(
                    operationType,
                    businessType,
                    businessId,
                    businessNo,
                    prepared,
                    subjectCode,
                    subjectName,
                    normalizedAmount,
                    remark,
                    defaultWarn,
                    defaultAlert,
                    allowOverrun);
        }
    }

    private boolean isRequireSubjectEnabled() {
        try {
            R<BusinessRuleDTO> result = remoteBusinessRuleService.getEffectiveRule(RULE_REQUIRE_SUBJECT);
            if (result != null && result.isSuccess() && result.getData() != null) {
                BusinessRuleDTO rule = result.getData();
                return Integer.valueOf(1).equals(rule.getEnabled())
                        && (rule.getThresholdValue() == null || rule.getThresholdValue().compareTo(BigDecimal.ONE) >= 0);
            }
        } catch (Exception e) {
            log.debug("读取预算科目必填规则失败，默认不阻断: {}", e.getMessage());
        }
        return false;
    }

    private void validateReserveBeforeWrite(OaBudgetLine line,
                                            String businessType,
                                            Long businessId,
                                            String subjectCode,
                                            BigDecimal amount,
                                            BigDecimal defaultBlock) {
        BigDecimal available = defaultDecimal(line.getAvailableAmount());
        if (available.compareTo(amount) < 0) {
            throw new IllegalArgumentException("预算额度不足: " + subjectCode);
        }
        BigDecimal total = defaultDecimal(line.getAmount());
        BigDecimal projectedUsed = defaultDecimal(line.getReservedAmount())
                .add(defaultDecimal(line.getActualAmount()))
                .add(amount);
        BigDecimal projectedRatio = total.compareTo(BigDecimal.ZERO) > 0
                ? projectedUsed.divide(total, 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal blockThreshold = defaultRatio(line.getBlockRatio(), defaultBlock);
        if (projectedRatio.compareTo(blockThreshold) >= 0) {
            recordRuleHit(RULE_BLOCK, businessType, businessId, blockThreshold, projectedRatio, "BLOCK");
            throw new IllegalArgumentException("预算额度不足，已达到拦截阈值");
        }
    }

    private void applySingleTargetOperation(String operationType,
                                            String businessType,
                                            Long businessId,
                                            String businessNo,
                                            PreparedBudgetOperation prepared,
                                            String subjectCode,
                                            String subjectName,
                                            BigDecimal amount,
                                            String remark,
                                            BigDecimal defaultWarn,
                                            BigDecimal defaultAlert,
                                            boolean allowOverrun) {
        BudgetTargetContext target = prepared.target;
        OaBudgetPlan budget = prepared.budget;
        OaBudgetLine line = prepared.line;
        Long ledgerId = insertBudgetLedgerClaim(budget, line, target, operationType, businessType, businessId,
                businessNo, subjectCode, subjectName, amount, remark);
        if (ledgerId == null) {
            log.info("预算操作已存在，跳过重复处理: operationType={}, businessType={}, businessId={}, targetType={}, targetId={}, subjectCode={}",
                    operationType, businessType, businessId, target.targetType, target.targetId, subjectCode);
            return;
        }

        int updated = switch (operationType) {
            case "RESERVE" -> budgetLineMapper.reserveAmount(line.getLineId(), amount);
            case "RELEASE" -> budgetLineMapper.releaseAmount(line.getLineId(), amount);
            case "WRITEOFF" -> allowOverrun
                    ? budgetLineMapper.forceWriteoffAmount(line.getLineId(), amount)
                    : budgetLineMapper.writeoffAmount(line.getLineId(), amount);
            default -> throw new IllegalArgumentException("不支持的预算操作类型: " + operationType);
        };
        if (updated <= 0) {
            throw new IllegalStateException("预算额度不足或预算行已并发变更，请重试: " + subjectCode);
        }

        OaBudgetLine latest = budgetLineMapper.selectById(line.getLineId());
        if (latest == null) {
            throw new IllegalStateException("预算科目不存在: " + subjectCode);
        }
        if ("RESERVE".equals(operationType)) {
            BigDecimal total = defaultDecimal(latest.getAmount());
            BigDecimal executionRatio = total.compareTo(BigDecimal.ZERO) > 0
                    ? defaultDecimal(latest.getActualAmount()).add(defaultDecimal(latest.getReservedAmount()))
                    .divide(total, 4, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            recordNonBlockingThresholds(budget, latest, businessType, businessId, executionRatio,
                    defaultRatio(latest.getWarningRatio(), defaultWarn),
                    defaultRatio(latest.getAlertRatio(), defaultAlert));
        }
        budgetLedgerMapper.updateAvailableAfter(ledgerId, latest.getAvailableAmount());
        refreshBudgetComputedAmounts(budget.getBudgetId());
    }

    private Long insertBudgetLedgerClaim(OaBudgetPlan budget,
                                         OaBudgetLine line,
                                         BudgetTargetContext target,
                                         String operationType,
                                         String businessType,
                                         Long businessId,
                                         String businessNo,
                                         String subjectCode,
                                         String subjectName,
                                         BigDecimal amount,
                                         String remark) {
        if (hasBudgetLedger(budget.getTenantId(), target, operationType, businessType, businessId, subjectCode)) {
            return null;
        }
        OaBudgetLedger ledger = new OaBudgetLedger();
        ledger.setTenantId(budget.getTenantId());
        ledger.setBudgetId(budget.getBudgetId());
        ledger.setLineId(line.getLineId());
        ledger.setTargetType(target.targetType);
        ledger.setTargetId(target.targetId);
        ledger.setBusinessType(businessType);
        ledger.setBusinessId(businessId);
        ledger.setBusinessNo(businessNo);
        ledger.setSubjectCode(subjectCode);
        ledger.setSubjectName(StringUtils.hasText(subjectName) ? subjectName : line.getSubjectName());
        ledger.setOperationType(operationType);
        ledger.setAmount(amount);
        ledger.setAvailableAfter(defaultDecimal(line.getAvailableAmount()));
        ledger.setStatus("VALID");
        ledger.setRemark(remark);
        ledger.setCreateBy(resolveUserName());
        ledger.setCreateTime(LocalDateTime.now());
        try {
            budgetLedgerMapper.insert(ledger);
            return ledger.getLedgerId();
        } catch (DuplicateKeyException ex) {
            if (hasBudgetLedger(budget.getTenantId(), target, operationType, businessType, businessId, subjectCode)) {
                return null;
            }
            throw ex;
        }
    }

    private boolean hasBudgetLedger(Long tenantId,
                                    BudgetTargetContext target,
                                    String operationType,
                                    String businessType,
                                    Long businessId,
                                    String subjectCode) {
        long count = budgetLedgerMapper.countByUniqueClaim(
                tenantId,
                target.targetType,
                target.targetId,
                operationType,
                businessType,
                businessId,
                subjectCode);
        return count > 0L;
    }

    private void recordNonBlockingThresholds(OaBudgetPlan budget,
                                             OaBudgetLine line,
                                             String businessType,
                                             Long businessId,
                                             BigDecimal executionRatio,
                                             BigDecimal warnThreshold,
                                             BigDecimal alertThreshold) {
        if (executionRatio.compareTo(alertThreshold) >= 0) {
            recordRuleHit(RULE_ALERT, businessType, businessId, alertThreshold, executionRatio, "ALERT");
            log.warn("预算告警: budgetId={}, lineId={}, ratio={}", budget.getBudgetId(), line.getLineId(), executionRatio);
            return;
        }
        if (executionRatio.compareTo(warnThreshold) >= 0) {
            recordRuleHit(RULE_WARN, businessType, businessId, warnThreshold, executionRatio, "WARN");
            log.warn("预算预警: budgetId={}, lineId={}, ratio={}", budget.getBudgetId(), line.getLineId(), executionRatio);
        }
    }

    private OaBudgetPlan findEffectiveBudget(String targetType, Long targetId) {
        return baseMapper.selectEffectiveBudget(targetType, targetId);
    }

    private void fillSummary(BudgetExecutionSummaryVO summary, BigDecimal total, BigDecimal reserved, BigDecimal actual, BigDecimal available,
                             BigDecimal warn, BigDecimal alert, BigDecimal block) {
        summary.setTotalAmount(defaultDecimal(total));
        summary.setReservedAmount(defaultDecimal(reserved));
        summary.setActualAmount(defaultDecimal(actual));
        summary.setAvailableAmount(defaultDecimal(available));
        summary.setWarningThreshold(warn);
        summary.setAlertThreshold(alert);
        summary.setBlockThreshold(block);
        BigDecimal ratio = defaultDecimal(total).compareTo(BigDecimal.ZERO) > 0
                ? defaultDecimal(actual).add(defaultDecimal(reserved)).divide(defaultDecimal(total), 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        summary.setExecutionRatio(ratio);
        summary.setThresholdStatus(resolveThresholdStatus(ratio, warn, alert, block));
    }

    private String resolveThresholdStatus(BigDecimal ratio, BigDecimal warn, BigDecimal alert, BigDecimal block) {
        if (ratio.compareTo(block) >= 0) {
            return "BLOCK";
        }
        if (ratio.compareTo(alert) >= 0) {
            return "ALERT";
        }
        if (ratio.compareTo(warn) >= 0) {
            return "WARN";
        }
        return "NORMAL";
    }

    private OaBudgetSubject findSubjectByCode(String subjectCode) {
        return budgetSubjectMapper.selectBySubjectCode(subjectCode);
    }

    private BigDecimal resolveThresholdRule(String ruleCode, BigDecimal fallback) {
        try {
            R<BusinessRuleDTO> result = remoteBusinessRuleService.getEffectiveRule(ruleCode);
            if (result != null && result.isSuccess() && result.getData() != null && result.getData().getThresholdValue() != null) {
                return result.getData().getThresholdValue();
            }
        } catch (Exception e) {
            log.warn("读取预算规则失败: {}", ruleCode, e);
        }
        return fallback;
    }

    private void recordRuleHit(String ruleCode, String businessType, Long businessId,
                               BigDecimal thresholdValue, BigDecimal actualValue, String effect) {
        try {
            BusinessRuleHitRecordDTO record = new BusinessRuleHitRecordDTO();
            record.setTenantId(resolveTenantId());
            record.setRuleCode(ruleCode);
            record.setBusinessType(businessType);
            record.setBusinessId(businessId);
            record.setThresholdValue(thresholdValue);
            record.setActualValue(actualValue);
            record.setEffect(effect);
            record.setHitResult(effect);
            remoteBusinessRuleService.recordHit(record);
        } catch (Exception e) {
            log.warn("写入预算规则命中记录失败: ruleCode={}, businessId={}", ruleCode, businessId, e);
        }
    }

    private Long resolveTenantId() {
        return UserContext.getTenantId() == null ? 100000L : UserContext.getTenantId();
    }

    private String resolveUserName() {
        return StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system";
    }

    public OaBudgetAdjustment getAdjustmentById(Long adjustmentId) {
        return budgetAdjustmentMapper.selectById(adjustmentId);
    }

    private BigDecimal defaultDecimal(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal defaultRatio(BigDecimal value, BigDecimal fallback) {
        return value == null ? fallback : value;
    }

    private record BudgetTargetContext(String targetType, Long targetId, String targetName) {
    }

    private record PreparedBudgetOperation(BudgetTargetContext target, OaBudgetPlan budget, OaBudgetLine line) {
    }
}
