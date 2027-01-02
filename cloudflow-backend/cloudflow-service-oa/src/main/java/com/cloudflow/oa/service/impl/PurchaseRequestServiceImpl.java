package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.redis.lock.DistributedLock;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.BizPaymentRequest;
import com.cloudflow.oa.domain.BizPurchaseItem;
import com.cloudflow.oa.domain.BizPurchaseRequest;
import com.cloudflow.oa.domain.SysConsumable;
import com.cloudflow.oa.domain.SysSupplier;
import com.cloudflow.oa.domain.dto.PurchaseFromSuggestionDTO;
import com.cloudflow.oa.domain.dto.PurchaseReceiptDTO;
import com.cloudflow.oa.domain.vo.ConsumableResults;
import com.cloudflow.oa.domain.vo.PurchaseItemVO;
import com.cloudflow.oa.domain.vo.PurchaseRequestVO;
import com.cloudflow.oa.domain.vo.ThreeWayMatchVO;
import com.cloudflow.oa.mapper.BizPurchaseItemMapper;
import com.cloudflow.oa.mapper.BizPurchaseRequestMapper;
import com.cloudflow.oa.service.IConsumableService;
import com.cloudflow.oa.service.IOaBudgetService;
import com.cloudflow.oa.service.IPaymentRequestService;
import com.cloudflow.oa.service.IPurchaseRequestService;
import com.cloudflow.oa.service.ISupplierService;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.util.OaAttachmentUrlUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 行政采购申请 Service 实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PurchaseRequestServiceImpl extends ServiceImpl<BizPurchaseRequestMapper, BizPurchaseRequest>
        implements IPurchaseRequestService {

    private static final String STATUS_DRAFT = "DRAFT";
    private static final String STATUS_APPROVING = "APPROVING";
    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_PARTIAL_RECEIVED = "PARTIAL_RECEIVED";
    private static final String STATUS_RECEIVED = "RECEIVED";
    private static final String PAYMENT_STATUS_NONE = "NONE";
    private static final String PAYMENT_STATUS_DRAFT = "DRAFT";

    private final BizPurchaseItemMapper purchaseItemMapper;
    private final ISupplierService supplierService;
    private final IConsumableService consumableService;
    private final IPaymentRequestService paymentRequestService;
    private final IOaBudgetService oaBudgetService;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;
    private final OaSupplierGovernanceService supplierGovernance;
    private final OaRfqPurchaseSourceService purchaseSource;
    private final ConsumablePurchaseService consumablePurchases;
    private final OaThreeWayMatchService threeWayMatchService;

    @Override
    public Page<BizPurchaseRequest> queryPage(Integer pageNum, Integer pageSize, String status, Long supplierId, Long userId) {
        return (Page<BizPurchaseRequest>) baseMapper.selectPageByDataScope(
                new Page<>(pageNum, pageSize), status, supplierId, userId, DataScopeUtils.listScope());
    }

    @Override
    public PurchaseRequestVO getRequestWithItems(Long id) {
        return baseMapper.selectRequestWithItems(id);
    }

    @Override
    public PurchaseRequestVO getAccessibleRequestWithItems(Long id) {
        Long tenantId = UserContext.getTenantId();
        if (id == null || tenantId == null) {
            throw new ServiceException("采购申请不存在或无权访问", 403);
        }
        PurchaseRequestVO purchase = baseMapper.selectPrintableWithItems(id, tenantId, DataScopeUtils.listScope());
        if (purchase == null || !tenantId.equals(purchase.getTenantId()) || !Integer.valueOf(0).equals(purchase.getDeleted())) {
            throw new ServiceException("采购申请不存在或无权访问", 403);
        }
        return purchase;
    }

    @Override
    public String generatePurchaseNo() {
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Integer maxSeq = baseMapper.getTodayMaxSeq();
        int nextSeq = (maxSeq == null ? 0 : maxSeq) + 1;
        return String.format("CG%s%04d", today, nextSeq);
    }

    @Override
    @Audit(name = "创建采购申请", spel = "#purchase")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public boolean createPurchase(BizPurchaseRequest purchase, List<BizPurchaseItem> items) {
        purchaseSource.lockForCreate(purchase);
        normalizeAndValidatePurchase(purchase, items);
        purchase.setInstanceId(null);
        purchase.setPaymentRequestId(null);
        purchase.setVersion(0);
        fillSupplierSnapshot(purchase);
        fillUserSnapshot(purchase);
        LocalDateTime now = LocalDateTime.now();
        purchase.setPurchaseNo(generatePurchaseNo());
        purchase.setStatus(STATUS_DRAFT);
        purchase.setPaymentStatus(PAYMENT_STATUS_NONE);
        if (!StringUtils.hasText(purchase.getCurrency())) {
            purchase.setCurrency("CNY");
        }
        if (!StringUtils.hasText(purchase.getThreeWayMatchStatus())) {
            purchase.setThreeWayMatchStatus("UNMATCHED");
        }
        purchase.setDeleted(0);
        purchase.setCreateBy(UserContext.getUserName());
        purchase.setCreateTime(now);
        purchase.setUpdateBy(UserContext.getUserName());
        purchase.setUpdateTime(now);
        boolean saved = save(purchase);
        if (saved) {
            insertItems(purchase, items);
            purchaseSource.bind(purchase);
        }
        return saved;
    }

    @Override
    @Audit(name = "更新采购申请", spel = "#purchase", oldVal = "@purchaseRequestServiceImpl.getRequestWithItems(#purchase.id)")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public boolean updatePurchase(BizPurchaseRequest purchase, List<BizPurchaseItem> items) {
        if (purchase == null || purchase.getId() == null) {
            throw new IllegalArgumentException("采购申请ID不能为空");
        }
        BizPurchaseRequest persisted = purchaseSource.lockForWrite(purchase.getId(), purchase.getRfqId());
        if (persisted == null || !Integer.valueOf(0).equals(persisted.getDeleted())) {
            throw new IllegalArgumentException("采购申请不存在");
        }
        if (!STATUS_DRAFT.equals(persisted.getStatus())) {
            throw new IllegalArgumentException("只有草稿状态可以编辑");
        }
        purchaseSource.assertWritable(persisted);
        OaRecordSupport.update(purchase, persisted);
        purchase.setPurchaseNo(persisted.getPurchaseNo());
        purchase.setInstanceId(persisted.getInstanceId());
        purchase.setUserId(persisted.getUserId());
        purchase.setUserName(persisted.getUserName());
        purchase.setDeptId(persisted.getDeptId());
        purchase.setDeptName(persisted.getDeptName());
        purchase.setPaymentRequestId(persisted.getPaymentRequestId());
        purchase.setPaymentStatus(persisted.getPaymentStatus());
        normalizeAndValidatePurchase(purchase, items);
        fillSupplierSnapshot(purchase);
        purchase.setStatus(STATUS_DRAFT);
        purchase.setUpdateBy(UserContext.getUserName());
        purchase.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(purchase);
        if (updated) {
            purchaseItemMapper.deleteByPurchaseId(purchase.getId(), OaRecordSupport.tenantId());
            insertItems(purchase, items);
            purchaseSource.bind(purchase);
        }
        return updated;
    }

    @Override
    @Audit(name = "提交采购申请", spel = "#id", oldVal = "@purchaseRequestServiceImpl.getRequestWithItems(#id)")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DistributedLock(key = "'purchase:' + #id + ':submit'")
    public boolean submitPurchase(Long id) {
        BizPurchaseRequest reference = OaRecordSupport.active(getById(id));
        BizPurchaseRequest purchase = purchaseSource.lockForWrite(id, reference.getRfqId());
        if (purchase == null || !Integer.valueOf(0).equals(purchase.getDeleted())) {
            return false;
        }
        if (!STATUS_DRAFT.equals(purchase.getStatus())) {
            throw new IllegalArgumentException("只有草稿状态可以提交");
        }
        List<BizPurchaseItem> items = purchaseItemMapper.selectByPurchaseId(id, purchase.getTenantId());
        purchaseSource.assertWritable(purchase);
        normalizeAndValidatePurchase(purchase, items);
        compensateUserSnapshot(purchase);
        reserveBudget(purchase, items);

        long quantity = items.stream()
                .mapToLong(item -> {
                    Integer itemQuantity = item.getQuantity();
                    if (itemQuantity == null || itemQuantity <= 0) {
                        throw new IllegalStateException("采购审批原始数量无效");
                    }
                    return itemQuantity.longValue();
                })
                .sum();
        if (quantity <= 0L) {
            throw new IllegalStateException("采购审批数量无效");
        }
        String itemSummary = buildItemSummary(items);
        LocalDate expectedDate = purchase.getExpectedDate() == null ? null : purchase.getExpectedDate().toLocalDate();

        Map<String, Object> variables = new HashMap<>();
        variables.put("purchaseId", purchase.getId());
        variables.put("purchaseNo", purchase.getPurchaseNo());
        variables.put("amount", purchase.getTotalAmount());
        variables.put("totalAmount", purchase.getTotalAmount());
        variables.put("supplierName", purchase.getSupplierName());
        variables.put("userId", purchase.getUserId());
        variables.put("userName", purchase.getUserName());
        variables.put("deptName", purchase.getDeptName());
        variables.put("reason", purchase.getReason());
        variables.put("itemSummary", itemSummary);
        variables.put("itemName", itemSummary);
        variables.put("quantity", quantity);
        variables.put("expectedDate", expectedDate == null ? null : expectedDate.toString());

        String reservation = oaWorkflowBridgeService.submitApproval(
                OaBusinessTypes.PURCHASE_REQUEST,
                purchase.getId(),
                purchase.getPurchaseNo(),
                "purchase_request",
                variables);

        purchase.setStatus(STATUS_APPROVING);
        purchase.setInstanceId(reservation);
        purchase.setUpdateBy(UserContext.getUserName());
        purchase.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(purchase);
        if (!updated) {
            throw new IllegalStateException("采购申请提交失败，记录可能已被修改: " + id);
        }
        return true;
    }

    @Override
    @Audit(name = "采购分批入库", highRisk = true)
    public ConsumableResults.StockPosting receivePurchase(Long id, PurchaseReceiptDTO receipt) {
        return consumablePurchases.receive(id, receipt);
    }

    @Override
    @Audit(name = "采购生成付款申请", spel = "#id", oldVal = "@purchaseRequestServiceImpl.getRequestWithItems(#id)", diff = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public BizPaymentRequest createPaymentRequest(Long id) {
        BizPurchaseRequest reference = OaRecordSupport.active(getById(id));
        BizPurchaseRequest purchase = purchaseSource.lockForWrite(id, reference.getRfqId());
        if (purchase == null || !Integer.valueOf(0).equals(purchase.getDeleted())) {
            throw new IllegalArgumentException("采购申请不存在");
        }
        if (!STATUS_APPROVED.equals(purchase.getStatus()) && !STATUS_PARTIAL_RECEIVED.equals(purchase.getStatus())
                && !STATUS_RECEIVED.equals(purchase.getStatus())) {
            throw new IllegalArgumentException("只有审批通过后的采购申请可以生成付款申请");
        }
        if (purchase.getPaymentRequestId() != null) {
            BizPaymentRequest existing = paymentRequestService.getById(purchase.getPaymentRequestId());
            if (existing != null) {
                return existing;
            }
        }

        BizPaymentRequest payment = new BizPaymentRequest();
        payment.setTenantId(purchase.getTenantId());
        payment.setUserId(UserContext.getUserId());
        payment.setUserName(UserContext.getUserName());
        payment.setDeptId(purchase.getDeptId() != null ? purchase.getDeptId() : UserContext.getDeptId());
        payment.setDeptName(StringUtils.hasText(purchase.getDeptName()) ? purchase.getDeptName() : UserContext.getDeptName());
        payment.setProjectId(purchase.getProjectId());
        payment.setProjectName(purchase.getProjectName());
        payment.setCustomerId(purchase.getCustomerId());
        payment.setCustomerName(purchase.getCustomerName());
        List<BizPurchaseItem> purchaseItems = purchaseItemMapper.selectByPurchaseId(purchase.getId(), purchase.getTenantId());
        if (threeWayMatchService != null) {
            ThreeWayMatchVO match = threeWayMatchService.evaluate(
                    purchase, purchaseItems, threeWayMatchService.collectLinkedInvoices(purchase));
            purchase.setThreeWayMatchStatus(match.getMatchStatus());
            if ("VARIANCE_BLOCKED".equals(match.getMatchStatus())) {
                throw new IllegalArgumentException("三单匹配差异超容差，禁止生成付款申请：" + String.join("；", match.getBlockingReasons()));
            }
            if (match.isEnforceBlocking() && !match.getBlockingReasons().isEmpty()) {
                throw new IllegalArgumentException("三单匹配未通过：" + String.join("；", match.getBlockingReasons()));
            }
        }
        List<OaBudgetSubjectAggregator.SubjectBucket> purchaseBuckets = OaBudgetSubjectAggregator.aggregatePurchaseItems(
                purchaseItems,
                purchase.getBudgetSubjectCode(),
                purchase.getBudgetSubjectName(),
                purchase.getTotalAmount());
        if (StringUtils.hasText(purchase.getBudgetSubjectCode())) {
            payment.setBudgetSubjectCode(purchase.getBudgetSubjectCode());
            payment.setBudgetSubjectName(purchase.getBudgetSubjectName());
        } else if (!purchaseBuckets.isEmpty()) {
            payment.setBudgetSubjectCode(purchaseBuckets.get(0).subjectCode());
            payment.setBudgetSubjectName(purchaseBuckets.get(0).subjectName());
        }
        payment.setPaymentNo(paymentRequestService.generatePaymentNo());
        payment.setPayeeName(purchase.getSupplierName());
        payment.setPayeeAccount(purchase.getSupplierAccount());
        payment.setPayeeBank(purchase.getSupplierBank());
        payment.setAmount(purchase.getTotalAmount());
        payment.setPaymentType("PURCHASE");
        payment.setReason("采购申请 " + purchase.getPurchaseNo() + " 付款：" + purchase.getReason());
        payment.setExpectedDate(purchase.getExpectedDate());
        payment.setAttachmentUrl(purchase.getAttachmentUrl());
        payment.setStatus(STATUS_DRAFT);
        LocalDateTime now = LocalDateTime.now();
        payment.setCreateBy(UserContext.getUserName());
        payment.setCreateTime(now);
        payment.setUpdateBy(UserContext.getUserName());
        payment.setUpdateTime(now);
        if (!paymentRequestService.createPayment(payment)) {
            throw new IllegalStateException("创建付款申请失败");
        }

        purchase.setPaymentRequestId(payment.getId());
        purchase.setPaymentStatus(PAYMENT_STATUS_DRAFT);
        purchase.setUpdateBy(UserContext.getUserName());
        purchase.setUpdateTime(now);
        OaRecordSupport.saved(baseMapper.updateById(purchase));
        return payment;
    }

    @Override
    @Audit(name = "补货建议生成采购草稿", spel = "#dto")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public PurchaseRequestVO createFromSuggestion(PurchaseFromSuggestionDTO dto) {
        if (dto == null || dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new IllegalArgumentException("补货明细不能为空");
        }
        BizPurchaseRequest purchase = new BizPurchaseRequest();
        purchase.setSupplierId(resolveSuggestionSupplierId(dto));
        purchase.setExpectedDate(dto.getExpectedDate());
        purchase.setReason(StringUtils.hasText(dto.getReason()) ? dto.getReason() : "低库存补货采购");
        List<BizPurchaseItem> items = new ArrayList<>();
        for (PurchaseFromSuggestionDTO.Item source : dto.getItems()) {
            if (source == null || source.getConsumableId() == null || source.getQuantity() == null || source.getQuantity() <= 0) {
                continue;
            }
            BizPurchaseItem item = new BizPurchaseItem();
            item.setConsumableId(source.getConsumableId());
            item.setQuantity(source.getQuantity());
            item.setUnitPrice(BigDecimal.ZERO);
            items.add(item);
        }
        if (items.isEmpty()) {
            throw new IllegalArgumentException("有效补货明细不能为空");
        }
        if (!createPurchase(purchase, items)) {
            throw new IllegalStateException("创建采购草稿失败");
        }
        return getRequestWithItems(purchase.getId());
    }

    @Override
    @Audit(name = "更新付款状态", diff = true, highRisk = true)
    public void updatePaymentStatus(Long paymentRequestId, String paymentStatus) {
        if (paymentRequestId == null || !StringUtils.hasText(paymentStatus)) {
            return;
        }
        baseMapper.updatePaymentStatusByPaymentRequestId(
                paymentRequestId,
                paymentStatus,
                WorkflowCallbackConstants.WORKFLOW_UPDATE_BY,
                LocalDateTime.now());
    }

    @Override
    public void releaseBudgetOnRejected(Long purchaseId) {
        PurchaseRequestVO purchase = getRequestWithItems(purchaseId);
        if (purchase == null) {
            return;
        }
        releaseBudget(purchase);
    }

    @Override
    @Audit(name = "删除草稿采购申请", highRisk = true, spel = "#id")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void deleteDraft(Long id) {
        BizPurchaseRequest reference = OaRecordSupport.active(getById(id));
        BizPurchaseRequest purchase = purchaseSource.lockForWrite(id, reference.getRfqId());
        purchaseSource.assertWritable(purchase);
        if (purchase.getRfqId() != null || !purchaseSource.activeSources(id).isEmpty()) {
            throw new IllegalArgumentException("采购已关联询价，请保留原始单据用于追溯");
        }
        purchase.setDeleted(1);
        OaRecordSupport.touch(purchase);
        OaRecordSupport.saved(baseMapper.updateById(purchase));
    }

    private void normalizeAndValidatePurchase(BizPurchaseRequest purchase, List<BizPurchaseItem> items) {
        if (purchase != null && purchase.getSupplierId() != null) {
            supplierGovernance.assertSupplierAllowed(purchase.getSupplierId(), "PURCHASE");
        }
        if (purchase == null) {
            throw new IllegalArgumentException("采购申请不能为空");
        }
        if (purchase.getSupplierId() == null) {
            throw new IllegalArgumentException("请选择供应商");
        }
        if (!StringUtils.hasText(purchase.getReason())) {
            throw new IllegalArgumentException("采购事由不能为空");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("采购明细不能为空");
        }
        purchase.setAttachmentUrl(
                OaAttachmentUrlUtils.normalizeMultiAttachmentUrls(purchase.getAttachmentUrl(), "采购申请附件")
        );

        BigDecimal total = BigDecimal.ZERO;
        for (BizPurchaseItem item : items) {
            validateAndFillItem(item);
            total = total.add(item.getAmount());
        }
        purchase.setTotalAmount(total);
        purchaseSource.validateAndFill(purchase, items);
    }

    private void validateAndFillItem(BizPurchaseItem item) {
        if (item == null) {
            throw new IllegalArgumentException("采购明细不能为空");
        }
        String rawType = StringUtils.hasText(item.getItemType()) ? item.getItemType().trim().toUpperCase() : "CONSUMABLE";
        if (!java.util.Set.of("CONSUMABLE", "ASSET", "SERVICE", "GOODS").contains(rawType)) {
            throw new IllegalArgumentException("采购类目无效，仅支持 CONSUMABLE/ASSET/SERVICE/GOODS");
        }
        item.setItemType(rawType);
        if (item.getQuantity() == null || item.getQuantity() <= 0) {
            throw new IllegalArgumentException("采购数量必须大于0");
        }
        if (item.getUnitPrice() == null || item.getUnitPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("采购单价不能小于0");
        }
        if ("CONSUMABLE".equals(rawType) || item.getConsumableId() != null) {
            if (item.getConsumableId() == null) {
                throw new IllegalArgumentException("请选择采购耗材");
            }
            SysConsumable consumable = consumableService.getById(item.getConsumableId());
            if (consumable == null) {
                throw new IllegalArgumentException("耗材不存在，consumableId=" + item.getConsumableId());
            }
            item.setConsumableName(consumable.getName());
            item.setModel(consumable.getModel());
            item.setUnit(consumable.getUnit());
        } else {
            if (!StringUtils.hasText(item.getConsumableName())) {
                throw new IllegalArgumentException("非耗材采购明细必须填写物品或服务名称");
            }
            item.setConsumableName(item.getConsumableName().trim());
            if (!StringUtils.hasText(item.getUnit())) {
                item.setUnit("SERVICE".equals(rawType) ? "项" : "件");
            } else {
                item.setUnit(item.getUnit().trim());
            }
            if (StringUtils.hasText(item.getSpec())) {
                item.setSpec(item.getSpec().trim());
            }
        }
        item.setAmount(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        item.setReceivedQuantity(item.getReceivedQuantity() == null ? 0 : Math.max(0, item.getReceivedQuantity()));
    }

    private void fillSupplierSnapshot(BizPurchaseRequest purchase) {
        SysSupplier supplier = supplierService.getById(purchase.getSupplierId());
        if (supplier == null || !Integer.valueOf(0).equals(supplier.getDeleted())) {
            throw new IllegalArgumentException("供应商不存在");
        }
        if (!"ACTIVE".equals(supplier.getStatus())) {
            throw new IllegalArgumentException("供应商已停用");
        }
        purchase.setSupplierName(supplier.getSupplierName());
        purchase.setSupplierContact(supplier.getContactName());
        purchase.setSupplierPhone(supplier.getContactPhone());
        purchase.setSupplierBank(supplier.getBankName());
        purchase.setSupplierAccount(supplier.getBankAccount());
    }

    private void fillUserSnapshot(BizPurchaseRequest purchase) {
        purchase.setTenantId(UserContext.getTenantId());
        purchase.setUserId(UserContext.getUserId());
        purchase.setUserName(UserContext.getUserName());
        purchase.setDeptId(UserContext.getDeptId());
        purchase.setDeptName(UserContext.getDeptName());
    }

    private void compensateUserSnapshot(BizPurchaseRequest purchase) {
        if (purchase.getTenantId() == null) {
            purchase.setTenantId(UserContext.getTenantId());
        }
        if (purchase.getUserId() == null) {
            purchase.setUserId(UserContext.getUserId());
        }
        if (!StringUtils.hasText(purchase.getUserName())) {
            purchase.setUserName(UserContext.getUserName());
        }
        if (purchase.getDeptId() == null) {
            purchase.setDeptId(UserContext.getDeptId());
        }
        if (!StringUtils.hasText(purchase.getDeptName())) {
            purchase.setDeptName(UserContext.getDeptName());
        }
    }

    private void insertItems(BizPurchaseRequest purchase, List<BizPurchaseItem> items) {
        for (BizPurchaseItem item : items) {
            item.setTenantId(purchase.getTenantId());
            item.setPurchaseId(purchase.getId());
            item.setId(null);
            item.setReceivedQuantity(0);
            purchaseItemMapper.insert(item);
        }
    }

    private Long resolveSuggestionSupplierId(PurchaseFromSuggestionDTO dto) {
        if (dto.getSupplierId() != null) {
            return dto.getSupplierId();
        }
        Long supplierId = null;
        for (PurchaseFromSuggestionDTO.Item item : dto.getItems()) {
            if (item == null || item.getConsumableId() == null) {
                continue;
            }
            SysConsumable consumable = consumableService.getById(item.getConsumableId());
            if (consumable == null || consumable.getDefaultSupplierId() == null) {
                continue;
            }
            if (supplierId == null) {
                supplierId = consumable.getDefaultSupplierId();
                continue;
            }
            if (!supplierId.equals(consumable.getDefaultSupplierId())) {
                throw new IllegalArgumentException("多条补货建议存在不同默认供应商，请手动选择供应商");
            }
        }
        if (supplierId == null) {
            throw new IllegalArgumentException("请选择供应商");
        }
        return supplierId;
    }

    private String buildItemSummary(List<BizPurchaseItem> items) {
        if (items == null || items.isEmpty()) {
            return "";
        }
        List<String> summaries = new ArrayList<>();
        for (BizPurchaseItem item : items) {
            summaries.add(item.getConsumableName() + " x " + item.getQuantity() + Objects.toString(item.getUnit(), ""));
        }
        return String.join("，", summaries);
    }

    private void reserveBudget(BizPurchaseRequest purchase, List<BizPurchaseItem> items) {
        List<OaBudgetSubjectAggregator.SubjectBucket> buckets = OaBudgetSubjectAggregator.aggregatePurchaseItems(
                items,
                purchase.getBudgetSubjectCode(),
                purchase.getBudgetSubjectName(),
                purchase.getTotalAmount());
        if (buckets.isEmpty()) {
            oaBudgetService.reserveBudget(
                    OaBusinessTypes.PURCHASE_REQUEST,
                    purchase.getId(),
                    purchase.getPurchaseNo(),
                    purchase.getDeptId(),
                    purchase.getDeptName(),
                    purchase.getProjectId(),
                    purchase.getProjectName(),
                    purchase.getBudgetSubjectCode(),
                    purchase.getBudgetSubjectName(),
                    purchase.getTotalAmount(),
                    "采购提交占用预算"
            );
            return;
        }
        for (OaBudgetSubjectAggregator.SubjectBucket bucket : buckets) {
            oaBudgetService.reserveBudget(
                    OaBusinessTypes.PURCHASE_REQUEST,
                    purchase.getId(),
                    purchase.getPurchaseNo(),
                    purchase.getDeptId(),
                    purchase.getDeptName(),
                    purchase.getProjectId(),
                    purchase.getProjectName(),
                    bucket.subjectCode(),
                    bucket.subjectName(),
                    bucket.amount(),
                    "采购按科目聚合占用预算"
            );
        }
    }

    private void releaseBudget(PurchaseRequestVO purchase) {
        List<OaBudgetSubjectAggregator.SubjectBucket> buckets = OaBudgetSubjectAggregator.aggregatePurchase(purchase);
        for (OaBudgetSubjectAggregator.SubjectBucket bucket : buckets) {
            oaBudgetService.releaseBudget(
                    OaBusinessTypes.PURCHASE_REQUEST,
                    purchase.getId(),
                    purchase.getPurchaseNo(),
                    purchase.getDeptId(),
                    purchase.getDeptName(),
                    purchase.getProjectId(),
                    purchase.getProjectName(),
                    bucket.subjectCode(),
                    bucket.subjectName(),
                    bucket.amount(),
                    "采购驳回按科目聚合释放预算"
            );
        }
    }
}
