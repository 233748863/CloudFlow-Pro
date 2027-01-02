package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.redis.lock.DistributedLock;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.BizExpenseClaim;
import com.cloudflow.oa.domain.BizExpenseItem;
import com.cloudflow.oa.domain.VehicleExpense;
import com.cloudflow.oa.domain.dto.BusinessRuleDTO;
import com.cloudflow.oa.domain.dto.BusinessRuleHitRecordDTO;
import com.cloudflow.oa.domain.vo.ExpenseClaimVO;
import com.cloudflow.oa.domain.vo.ExpenseItemVO;
import com.cloudflow.oa.domain.vo.MonthlyAmountStatVO;
import com.cloudflow.oa.domain.vo.OaExpenseExceedResultVO;
import com.cloudflow.oa.event.ExpenseClaimPaidEvent;
import com.cloudflow.oa.mapper.BizExpenseClaimMapper;
import com.cloudflow.oa.mapper.BizExpenseItemMapper;
import com.cloudflow.oa.mapper.OaIdentityReferenceMapper;
import com.cloudflow.oa.mapper.VehicleExpenseMapper;
import com.cloudflow.oa.service.BudgetReserveResult;
import com.cloudflow.oa.service.IExpenseClaimService;
import com.cloudflow.oa.service.IOaBudgetService;
import com.cloudflow.oa.service.IOaExpenseStandardService;
import com.cloudflow.oa.service.IOaTraceEventService;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.service.remote.RemoteBusinessRuleService;
import com.cloudflow.oa.util.OaAttachmentUrlUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 报销申请Service实现类
 */
@Slf4j
@Service
public class ExpenseClaimServiceImpl extends ServiceImpl<BizExpenseClaimMapper, BizExpenseClaim>
        implements IExpenseClaimService {

    @Autowired
    private BizExpenseItemMapper expenseItemMapper;

    @Autowired
    private OaIdentityReferenceMapper identities;

    @Autowired
    private VehicleExpenseMapper vehicleExpenseMapper;

    @Autowired
    private RemoteBusinessRuleService remoteBusinessRuleService;

    @Autowired
    private IOaTraceEventService oaTraceEventService;

    @Autowired
    private IOaBudgetService oaBudgetService;

    @Autowired(required = false)
    private com.cloudflow.oa.finance.service.FinAccountingService finAccountingService;

    @Autowired
    private IOaExpenseStandardService oaExpenseStandardService;

    @Autowired
    private OaWorkflowBridgeService oaWorkflowBridgeService;

    @Autowired
    private OutboxPublisher outboxPublisher;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public Page<BizExpenseClaim> queryPage(Integer pageNum, Integer pageSize, String status, String category, Long userId) {
        return (Page<BizExpenseClaim>) baseMapper.selectPageByDataScope(
                new Page<>(pageNum, pageSize), status, category, userId, DataScopeUtils.listScope());
    }

    @Override
    public List<BizExpenseClaim> listForExport(String status, String category, Long userId) {
        return baseMapper.selectListByDataScope(status, category, userId, DataScopeUtils.listScope());
    }

    @Override
    public ExpenseClaimVO getClaimWithItems(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("报销申请ID不能为空");
        }
        ExpenseClaimVO claim = baseMapper.selectClaimWithItems(id, DataScopeUtils.listScope());
        if (claim == null) {
            throw new IllegalArgumentException("报销申请不存在或无权访问");
        }
        return claim;
    }

    @Override
    public String generateClaimNo() {
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Integer maxSeq = baseMapper.getTodayMaxSeq();
        int nextSeq = (maxSeq == null ? 0 : maxSeq) + 1;
        return String.format("BX%s%04d", today, nextSeq);
    }

    @Override
    @Audit(name = "创建报销申请", spel = "#claim")
    @Transactional(rollbackFor = Exception.class)
    public boolean createClaim(BizExpenseClaim claim, List<BizExpenseItem> items) {
        normalizeClaimItems(claim, items);
        claim.setUserId(UserContext.getUserId());
        claim.setUserName(UserContext.getUserName());
        claim.setDeptId(UserContext.getDeptId());
        claim.setDeptName(UserContext.getDeptName());
        claim.setTenantId(requireTenantId());
        LocalDateTime now = LocalDateTime.now();
        claim.setCreateBy(UserContext.getUserName());
        claim.setCreateTime(now);
        claim.setUpdateTime(now);
        claim.setClaimNo(generateClaimNo());
        claim.setStatus("DRAFT");

        boolean result = save(claim);
        if (result && items != null && !items.isEmpty()) {
            for (BizExpenseItem item : items) {
                item.setClaimId(claim.getId());
                expenseItemMapper.insert(item);
            }
        }
        return result;
    }

    @Override
    @Audit(name = "更新报销申请", spel = "#claim", oldVal = "@expenseClaimServiceImpl.getById(#claim.id)")
    @Transactional(rollbackFor = Exception.class)
    public boolean updateClaim(BizExpenseClaim claim, List<BizExpenseItem> items) {
        normalizeClaimItems(claim, items);
        BizExpenseClaim existing = baseMapper.lockClaim(claim.getId(), requireTenantId());
        if (existing == null || !Integer.valueOf(0).equals(existing.getDeleted())) {
            throw new IllegalArgumentException("报销申请不存在");
        }
        getClaimWithItems(claim.getId());
        assertStatus(existing.getStatus(), Set.of("DRAFT", "REJECTED"), "当前状态不允许修改");
        claim.setTenantId(existing.getTenantId());
        claim.setUserId(existing.getUserId());
        claim.setUserName(existing.getUserName());
        claim.setDeptId(existing.getDeptId());
        claim.setDeptName(existing.getDeptName());
        claim.setClaimNo(existing.getClaimNo());
        claim.setStatus(existing.getStatus());
        claim.setDeleted(existing.getDeleted());
        claim.setCreateBy(existing.getCreateBy());
        claim.setCreateTime(existing.getCreateTime());
        claim.setUpdateBy(UserContext.getUserName());
        claim.setUpdateTime(LocalDateTime.now());

        boolean result = updateById(claim);
        if (result) {
            expenseItemMapper.deleteByClaimId(claim.getId());

            if (items != null && !items.isEmpty()) {
                for (BizExpenseItem item : items) {
                    item.setClaimId(claim.getId());
                    expenseItemMapper.insert(item);
                }
            }
        }
        return result;
    }

    @Override
    @Audit(name = "删除报销申请", spel = "#ids", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteClaims(Long[] ids) {
        if (ids == null || ids.length == 0) {
            return false;
        }
        Long tenantId = requireTenantId();
        String operator = UserContext.getUserName();
        LocalDateTime now = LocalDateTime.now();
        for (Long id : ids) {
            ExpenseClaimVO existing = getClaimWithItems(id);
            assertStatus(existing.getStatus(), Set.of("DRAFT", "REJECTED", "CANCELLED"), "当前状态不允许删除");
            int updated = baseMapper.softDeleteByTenant(id, tenantId, operator, now);
            if (updated <= 0) {
                throw new IllegalStateException("报销申请删除失败: " + id);
            }
        }
        return true;
    }

    @Override
    @Audit(name = "提交报销申请", spel = "#id", oldVal = "@expenseClaimServiceImpl.getById(#id)")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DistributedLock(key = "'expense:claim:' + #id + ':submit'")
    public boolean submitClaim(Long id) {
        BizExpenseClaim claim = baseMapper.lockClaim(id, requireTenantId());
        if (claim == null) {
            return false;
        }
        DataScopeUtils.assertOwnership(claim, BizExpenseClaim::getUserId, "报销单");
        assertStatus(claim.getStatus(), Set.of("DRAFT", "REJECTED"), "只有草稿或已驳回的报销申请可以提交");
        OaRecordSupport.require(identities.userForUpdate(claim.getUserId(), claim.getTenantId()), "报销申请人不存在");
        List<BizExpenseItem> items = expenseItemMapper.selectByClaimId(id);
        validateSubmissionItems(claim, items);
        evaluateExpenseAmountRule(claim);
        // OA-P0-3 超标校验, 命中后落表用于流程 CONDITION 分支
        OaExpenseExceedResultVO exceedResult = evaluateExpenseStandard(claim, items);
        reserveBudget(claim, items);

        Map<String, Object> variables = new HashMap<>();
        variables.put("claimId", claim.getId());
        variables.put("claimNo", claim.getClaimNo());
        variables.put("totalAmount", claim.getTotalAmount());
        variables.put("userId", claim.getUserId());
        variables.put("userName", claim.getUserName());
        variables.put("category", claim.getCategory());
        variables.put("description", claim.getDescription());
        variables.put("deptName", claim.getDeptName());
        variables.put("exceededStandard", claim.getExceededStandard() != null && claim.getExceededStandard() == 1);
        variables.put("exceededAmount", exceedResult != null && exceedResult.getTotalExceededAmount() != null
                ? exceedResult.getTotalExceededAmount() : BigDecimal.ZERO);
        variables.put("budgetExceeded", claim.getBudgetExceeded() != null && claim.getBudgetExceeded() == 1);
        variables.put("budgetExceededAmount", claim.getBudgetExceededAmount() != null
                ? claim.getBudgetExceededAmount() : BigDecimal.ZERO);

        String reservation = oaWorkflowBridgeService.submitApproval(
                OaBusinessTypes.EXPENSE_CLAIM,
                claim.getId(),
                claim.getClaimNo(),
                "expense_claim",
                variables);

        claim.setStatus("APPROVING");
        claim.setInstanceId(reservation);
        claim.setUpdateBy(UserContext.getUserName());
        claim.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(claim);
        if (!updated) {
            throw new IllegalStateException("报销申请提交失败，记录可能已被修改: " + id);
        }
        return true;
    }

    @Override
    @Audit(name = "确认报销打款", spel = "#id", oldVal = "@expenseClaimServiceImpl.getById(#id)")
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmPaid(Long id) {
        BizExpenseClaim claim = getById(id);
        if (claim == null || !Integer.valueOf(0).equals(claim.getDeleted())) {
            throw new IllegalArgumentException("报销申请不存在");
        }
        if (!"APPROVED".equals(claim.getStatus())) {
            throw new IllegalArgumentException("只有审批通过的报销申请才能确认打款");
        }

        claim.setStatus("PAID");
        claim.setUpdateBy(UserContext.getUserName());
        claim.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(claim);
        if (updated) {
            writeoffBudget(claim);
            if (finAccountingService != null) {
                finAccountingService.generateForExpenseClaim(claim);
            }

            ExpenseClaimPaidEvent event = new ExpenseClaimPaidEvent();
            event.setClaimId(claim.getId());
            event.setClaimNo(claim.getClaimNo());
            event.setUserId(claim.getUserId());
            event.setUserName(claim.getUserName());
            event.setTotalAmount(claim.getTotalAmount());
            event.setPaidAt(LocalDateTime.now());

            try {
                BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                        .eventType("EXPENSE_CLAIM_PAID")
                        .sourceModule("cloudflow-oa")
                        .sourceId(claim.getId())
                        .tenantId(claim.getTenantId())
                        .payload(objectMapper.writeValueAsString(event))
                        .build();
                outboxPublisher.publish(envelope);
            } catch (Exception e) {
                throw new IllegalStateException("报销单打款事件写入发件箱失败，本次打款确认已回滚", e);
            }
        }
        return updated;
    }

    @Override
    @Audit(name = "车辆费用转报销", spel = "#vehicleExpenseIds")
    @Transactional(rollbackFor = Exception.class)
    public boolean convertVehicleExpenseToClaim(List<Long> vehicleExpenseIds, Long userId) {
        if (vehicleExpenseIds == null || vehicleExpenseIds.isEmpty()) {
            return false;
        }

        List<VehicleExpense> vehicleExpenses = vehicleExpenseMapper.selectBatchIds(vehicleExpenseIds);
        if (vehicleExpenses.isEmpty()) {
            log.warn("未找到对应的车辆费用记录，IDs: {}", vehicleExpenseIds);
            return false;
        }

        long existingConvertedCount = expenseItemMapper.countByVehicleExpenseIds(vehicleExpenseIds);
        if (existingConvertedCount > 0L) {
            throw new IllegalArgumentException("所选费用中存在已转报销记录");
        }

        BizExpenseClaim claim = new BizExpenseClaim();
        claim.setClaimNo(generateClaimNo());
        claim.setUserId(userId);
        claim.setUserName(UserContext.getUserName());
        claim.setDeptId(UserContext.getDeptId());
        claim.setDeptName(UserContext.getDeptName());
        claim.setTenantId(requireTenantId());
        claim.setCategory("TRANSPORT");
        claim.setStatus("DRAFT");
        claim.setDescription("车辆费用转报销（共" + vehicleExpenses.size() + "笔）");
        LocalDateTime now = LocalDateTime.now();
        claim.setCreateBy(UserContext.getUserName());
        claim.setCreateTime(now);
        claim.setUpdateBy(UserContext.getUserName());
        claim.setUpdateTime(now);

        BigDecimal totalAmount = vehicleExpenses.stream()
                .map(VehicleExpense::getAmount)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        claim.setTotalAmount(totalAmount);

        boolean saved = save(claim);
        if (!saved) {
            return false;
        }

        for (VehicleExpense ve : vehicleExpenses) {
            BizExpenseItem item = new BizExpenseItem();
            item.setClaimId(claim.getId());
            item.setExpenseType(mapVehicleExpenseType(ve.getExpenseType()));
            item.setAmount(ve.getAmount());
            if (ve.getExpenseDate() != null) {
                item.setExpenseDate(ve.getExpenseDate());
            }
            item.setDescription(ve.getDescription());
            item.setReceiptUrl(
                    OaAttachmentUrlUtils.normalizeMultiAttachmentUrls(ve.getReceiptUrl(), "报销明细凭证附件")
            );
            item.setVehicleExpenseId(ve.getExpenseId());
            expenseItemMapper.insert(item);
        }

        log.info("车辆费用转报销成功，报销单号: {}，费用笔数: {}，总金额: {}",
                claim.getClaimNo(), vehicleExpenses.size(), totalAmount);
        return true;
    }

    private String mapVehicleExpenseType(String vehicleExpenseType) {
        if (vehicleExpenseType == null) {
            return "OTHER";
        }
        return switch (vehicleExpenseType) {
            case "1", "2", "3" -> "TRANSPORT";
            default -> "OTHER";
        };
    }

    @Override
    public List<MonthlyAmountStatVO> getMonthlyExpenseByDept(String month) {
        YearMonth targetMonth = YearMonth.parse(month);
        return listPaidClaimsForMonth(targetMonth).stream()
                .collect(Collectors.groupingBy(
                        claim -> StringUtils.hasText(claim.getDeptName()) ? claim.getDeptName() : "未分配部门",
                        Collectors.collectingAndThen(Collectors.toList(), rows -> {
                            BigDecimal total = rows.stream()
                                    .map(BizExpenseClaim::getTotalAmount)
                                    .filter(amount -> amount != null)
                                    .reduce(BigDecimal.ZERO, BigDecimal::add);
                            return MonthlyAmountStatVO.ofExpenseByDept(rows.get(0).getDeptName(), total, rows.size());
                        })))
                .values().stream().toList();
    }

    @Override
    public List<MonthlyAmountStatVO> getMonthlyExpenseByCategory(String month) {
        YearMonth targetMonth = YearMonth.parse(month);
        return listPaidClaimsForMonth(targetMonth).stream()
                .collect(Collectors.groupingBy(
                        claim -> StringUtils.hasText(claim.getCategory()) ? claim.getCategory() : "OTHER",
                        Collectors.collectingAndThen(Collectors.toList(), rows -> {
                            BigDecimal total = rows.stream()
                                    .map(BizExpenseClaim::getTotalAmount)
                                    .filter(amount -> amount != null)
                                    .reduce(BigDecimal.ZERO, BigDecimal::add);
                            return MonthlyAmountStatVO.ofExpenseByCategory(rows.get(0).getCategory(), total, rows.size());
                        })))
                .values().stream().toList();
    }

    private void normalizeClaimItems(BizExpenseClaim claim, List<BizExpenseItem> items) {
        if (claim == null) {
            throw new IllegalArgumentException("报销申请不能为空");
        }
        if (items == null || items.isEmpty()) {
            return;
        }
        for (BizExpenseItem item : items) {
            if (item.getCity() != null) {
                item.setCity(item.getCity().strip());
                if (item.getCity().length() > 60) {
                    throw new IllegalArgumentException("费用发生城市最多60个字符");
                }
            }
            item.setReceiptUrl(
                    OaAttachmentUrlUtils.normalizeMultiAttachmentUrls(item.getReceiptUrl(), "报销明细凭证附件")
            );
        }
    }

    private List<BizExpenseClaim> listPaidClaimsForMonth(YearMonth month) {
        return listForExport(null, null, null).stream()
                .filter(claim -> claim.getCreateTime() != null && YearMonth.from(claim.getCreateTime()).equals(month))
                .filter(claim -> Set.of("APPROVED", "PAID").contains(claim.getStatus()))
                .toList();
    }

    private Long requireTenantId() {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId不能为空");
        }
        return tenantId;
    }

    private void assertStatus(String status, Set<String> allowedStatuses, String message) {
        if (status == null || !allowedStatuses.contains(status)) {
            throw new IllegalArgumentException(message);
        }
    }

    private OaExpenseExceedResultVO evaluateExpenseStandard(BizExpenseClaim claim, List<BizExpenseItem> items) {
        OaExpenseExceedResultVO result = oaExpenseStandardService.validateExceed(claim, items);
        claim.setExceededStandard(result.isExceeded() ? 1 : 0);
        claim.setExceededAmount(result.getTotalExceededAmount());
        try {
            claim.setExceededDetail(objectMapper.writeValueAsString(result.getDetails()));
        } catch (com.fasterxml.jackson.core.JsonProcessingException failure) {
            throw new IllegalStateException("报销超标明细保存失败", failure);
        }
        return result;
    }

    private void validateSubmissionItems(BizExpenseClaim claim, List<BizExpenseItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("请至少填写一条报销明细");
        }
        BigDecimal total = BigDecimal.ZERO;
        for (BizExpenseItem item : items) {
            if (!StringUtils.hasText(item.getExpenseType()) || item.getExpenseDate() == null
                    || !StringUtils.hasText(item.getCity()) || item.getAmount() == null || item.getAmount().signum() <= 0) {
                throw new IllegalArgumentException("每条报销明细必须填写费用类型、发生日期、发生城市和正数金额");
            }
            total = total.add(item.getAmount());
        }
        claim.setTotalAmount(total);
    }

    private void evaluateExpenseAmountRule(BizExpenseClaim claim) {
        BusinessRuleDTO rule = getRule("oa.expense.amount.limit");
        if (rule == null || rule.getThresholdValue() == null || !Integer.valueOf(1).equals(rule.getEnabled())) {
            return;
        }
        BigDecimal totalAmount = claim.getTotalAmount() == null ? BigDecimal.ZERO : claim.getTotalAmount();
        if (totalAmount.compareTo(rule.getThresholdValue()) <= 0) {
            return;
        }
        String effect = StringUtils.hasText(rule.getEffect()) ? rule.getEffect().trim().toUpperCase() : "WARN";
        String message = "报销金额 " + totalAmount + " 超过规则阈值 " + rule.getThresholdValue();
        recordRuleHit(rule, "EXPENSE_CLAIM", claim.getId(), totalAmount, effect);
        if ("BLOCK".equals(effect)) {
            throw new IllegalArgumentException(message);
        }
        if ("WARN".equals(effect)) {
            oaTraceEventService.record(null, "EXPENSE_CLAIM", claim.getId(), "BUSINESS_RULE", null,
                    "RULE_WARN", "报销规则预警", message,
                    UserContext.getUserId(), UserContext.getUserName(), null);
            log.warn("报销申请触发规则预警，claimId={}, {}", claim.getId(), message);
        }
    }

    private void recordRuleHit(BusinessRuleDTO rule, String businessType, Long businessId, BigDecimal actualValue, String effect) {
        try {
            BusinessRuleHitRecordDTO record = new BusinessRuleHitRecordDTO();
            record.setTenantId(UserContext.getTenantId());
            record.setRuleCode(rule.getRuleCode());
            record.setBusinessType(businessType);
            record.setBusinessId(businessId);
            record.setThresholdValue(rule.getThresholdValue());
            record.setActualValue(actualValue);
            record.setEffect(effect);
            record.setHitResult(effect);
            remoteBusinessRuleService.recordHit(record);
        } catch (Exception e) {
            log.warn("写入业务规则命中记录失败，ruleCode={}, businessType={}, businessId={}",
                    rule == null ? null : rule.getRuleCode(), businessType, businessId, e);
        }
    }

    private BusinessRuleDTO getRule(String ruleCode) {
        try {
            R<BusinessRuleDTO> result = remoteBusinessRuleService.getEffectiveRule(ruleCode);
            if (result != null && result.isSuccess()) {
                return result.getData();
            }
        } catch (Exception e) {
            log.warn("读取业务规则失败，ruleCode={}", ruleCode, e);
        }
        return null;
    }

    private void reserveBudget(BizExpenseClaim claim, List<BizExpenseItem> items) {
        if (claim == null || claim.getId() == null) {
            return;
        }
        BigDecimal totalExceeded = BigDecimal.ZERO;
        boolean anyExceeded = false;

        List<OaBudgetSubjectAggregator.SubjectBucket> buckets = OaBudgetSubjectAggregator.aggregateExpenseItems(
                items,
                claim.getBudgetSubjectCode(),
                claim.getBudgetSubjectName(),
                claim.getTotalAmount());
        if (buckets.isEmpty()) {
            BudgetReserveResult reserveResult = oaBudgetService.reserveBudgetWithFallback(
                    OaBusinessTypes.EXPENSE_CLAIM,
                    claim.getId(),
                    claim.getClaimNo(),
                    claim.getDeptId(),
                    claim.getDeptName(),
                    claim.getProjectId(),
                    claim.getProjectName(),
                    claim.getBudgetSubjectCode(),
                    claim.getBudgetSubjectName(),
                    claim.getTotalAmount(),
                    "报销提交占用预算"
            );
            if (reserveResult != null && !reserveResult.isAccepted()) {
                anyExceeded = true;
                if (reserveResult.getExceededAmount() != null) {
                    totalExceeded = totalExceeded.add(reserveResult.getExceededAmount());
                }
            }
        } else {
            for (OaBudgetSubjectAggregator.SubjectBucket bucket : buckets) {
                BudgetReserveResult reserveResult = oaBudgetService.reserveBudgetWithFallback(
                        OaBusinessTypes.EXPENSE_CLAIM,
                        claim.getId(),
                        claim.getClaimNo(),
                        claim.getDeptId(),
                        claim.getDeptName(),
                        claim.getProjectId(),
                        claim.getProjectName(),
                        bucket.subjectCode(),
                        bucket.subjectName(),
                        bucket.amount(),
                        "报销按科目聚合占用预算"
                );
                if (reserveResult != null && !reserveResult.isAccepted()) {
                    anyExceeded = true;
                    if (reserveResult.getExceededAmount() != null) {
                        totalExceeded = totalExceeded.add(reserveResult.getExceededAmount());
                    }
                }
            }
        }

        if (anyExceeded) {
            claim.setBudgetExceeded(1);
            claim.setBudgetExceededAmount(totalExceeded);
        } else {
            claim.setBudgetExceeded(0);
            claim.setBudgetExceededAmount(BigDecimal.ZERO);
        }
    }

    private void writeoffBudget(BizExpenseClaim claim) {
        if (claim == null || claim.getId() == null) {
            return;
        }
        boolean allowOverrun = Integer.valueOf(1).equals(claim.getBudgetExceeded());
        List<BizExpenseItem> items = expenseItemMapper.selectByClaimId(claim.getId());
        List<OaBudgetSubjectAggregator.SubjectBucket> buckets = OaBudgetSubjectAggregator.aggregateExpenseItems(
                items,
                claim.getBudgetSubjectCode(),
                claim.getBudgetSubjectName(),
                claim.getTotalAmount());
        if (buckets.isEmpty()) {
            executeExpenseWriteoff(claim, claim.getBudgetSubjectCode(), claim.getBudgetSubjectName(),
                    claim.getTotalAmount(), "报销完成核销预算", allowOverrun);
            return;
        }
        for (OaBudgetSubjectAggregator.SubjectBucket bucket : buckets) {
            executeExpenseWriteoff(claim, bucket.subjectCode(), bucket.subjectName(),
                    bucket.amount(), "报销按科目聚合核销预算", allowOverrun);
        }
    }

    private void executeExpenseWriteoff(BizExpenseClaim claim,
                                        String subjectCode,
                                        String subjectName,
                                        BigDecimal amount,
                                        String remark,
                                        boolean allowOverrun) {
        if (allowOverrun) {
            oaBudgetService.writeoffBudgetAllowOverrun(
                    OaBusinessTypes.EXPENSE_CLAIM,
                    claim.getId(),
                    claim.getClaimNo(),
                    claim.getDeptId(),
                    claim.getDeptName(),
                    claim.getProjectId(),
                    claim.getProjectName(),
                    subjectCode,
                    subjectName,
                    amount,
                    remark + "（超预算特批）"
            );
            return;
        }
        oaBudgetService.writeoffBudget(
                OaBusinessTypes.EXPENSE_CLAIM,
                claim.getId(),
                claim.getClaimNo(),
                claim.getDeptId(),
                claim.getDeptName(),
                claim.getProjectId(),
                claim.getProjectName(),
                subjectCode,
                subjectName,
                amount,
                remark
        );
    }
}
