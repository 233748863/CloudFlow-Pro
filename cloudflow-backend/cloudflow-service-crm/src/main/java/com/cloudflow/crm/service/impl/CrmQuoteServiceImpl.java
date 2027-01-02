package com.cloudflow.crm.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.ProcessStartResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.pdf.HtmlToPdfSupport;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.crm.constant.CrmBusinessTypes;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmOpportunity;
import com.cloudflow.crm.domain.CrmOpportunityItem;
import com.cloudflow.crm.domain.CrmPriceBookEntry;
import com.cloudflow.crm.domain.CrmProduct;
import com.cloudflow.crm.domain.CrmQuote;
import com.cloudflow.crm.domain.CrmQuoteLine;
import com.cloudflow.crm.domain.vo.CrmQuoteDiffVO;
import com.cloudflow.crm.domain.vo.CrmQuoteLineVO;
import com.cloudflow.crm.domain.vo.CrmQuoteVO;
import com.cloudflow.crm.support.CrmControllerConverter;
import com.cloudflow.crm.domain.dto.InternalWorkflowStartDTO;
import com.cloudflow.crm.event.CrmQuoteSubmittedEvent;
import com.cloudflow.crm.exception.CrmBusinessException;
import com.cloudflow.crm.mapper.CrmOpportunityItemMapper;
import com.cloudflow.crm.mapper.CrmProductMapper;
import com.cloudflow.crm.mapper.CrmQuoteLineMapper;
import com.cloudflow.crm.mapper.CrmQuoteMapper;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.ICrmQuoteService;
import com.cloudflow.crm.service.deal.CrmQuoteAccessService;
import com.cloudflow.crm.service.deal.CrmQuoteContractLinkService;
import com.cloudflow.crm.service.deal.CrmQuoteTeamService;
import com.cloudflow.crm.service.opportunity.CrmOpportunityAccessService;
import com.cloudflow.crm.service.remote.RemoteOaService;
import com.cloudflow.crm.service.remote.RemoteWorkflowService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class CrmQuoteServiceImpl extends CrmServiceSupport<CrmQuoteMapper, CrmQuote>
        implements ICrmQuoteService {

    private static final String SCOPE_DEPT_COLUMN = "scope_dept_id";
    private static final String SCOPE_OWNER_COLUMN = "scope_owner_id";

    private final RemoteWorkflowService remoteWorkflowService;
    private final ICrmCustomerService crmCustomerService;
    private final RemoteOaService remoteOaService;
    private final CrmProductMapper productMapper;
    private final CrmQuoteLineMapper quoteLineMapper;
    private final CrmOpportunityItemMapper opportunityItemMapper;
    private final CrmOpportunityAccessService opportunityAccess;
    private final CrmPriceBookEntryService priceBookEntryService;
    private final OutboxPublisher outboxPublisher;
    private final ObjectMapper objectMapper;
    private final CrmCreditService creditService;
    private final CrmQuoteAccessService quoteAccess;
    private final CrmQuoteTeamService quoteTeams;
    private final CrmQuoteContractLinkService contractLinks;

    @Override
    public PageResult<CrmQuote> queryPage(CrmQuote query, PageQuery pageQuery) {
        return PageResult.build(baseMapper.selectPageByDataScope(
                pageQuery.build(),
                query,
                DataScopeUtils.listScope(SCOPE_DEPT_COLUMN, SCOPE_OWNER_COLUMN)));
    }

    @Override
    public PageResult<CrmQuoteVO> queryVoPage(CrmQuote query, PageQuery pageQuery) {
        return PageResult.build(baseMapper.selectVoPageByDataScope(
                pageQuery.build(),
                query,
                DataScopeUtils.listScope(SCOPE_DEPT_COLUMN, SCOPE_OWNER_COLUMN)));
    }

    @Override
    public CrmQuoteVO getQuoteDetail(Long quoteId) {
        if (quoteId == null) {
            throw new IllegalArgumentException("报价ID不能为空");
        }
        CrmQuoteVO vo = baseMapper.selectVoByIdWithDataScope(
                quoteId,
                DataScopeUtils.listScope(SCOPE_DEPT_COLUMN, SCOPE_OWNER_COLUMN));
        if (vo == null) {
            throw new IllegalArgumentException("报价不存在");
        }
        List<CrmQuoteLineVO> lineVos = listQuoteLines(quoteId).stream()
                .map(CrmControllerConverter::toQuoteLineVO)
                .toList();
        vo.setQuoteLines(lineVos);
        vo.setLines(lineVos);
        return vo;
    }

    @Override
    public CrmQuote getAccessibleQuote(Long quoteId) {
        if (quoteId == null) {
            throw new IllegalArgumentException("报价ID不能为空");
        }
        CrmQuote quote = baseMapper.selectByIdWithDataScope(
                quoteId,
                DataScopeUtils.listScope(SCOPE_DEPT_COLUMN, SCOPE_OWNER_COLUMN));
        if (quote == null) {
            throw new IllegalArgumentException("报价不存在");
        }
        return quote;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createQuote(CrmQuote quote, List<CrmQuoteLine> lines) {
        CrmRecordSupport.require(quote, "报价不能为空");
        if (quote.getContractId() != null || StringUtils.hasText(quote.getContractNo())) {
            throw new IllegalArgumentException("新报价不能直接关联合同");
        }
        quote.setStatus(CrmConstants.QuoteStatus.DRAFT);
        if (quote.getRevisionNo() == null || quote.getRevisionNo() < 1) {
            quote.setRevisionNo(1);
        }
        if (quote.getCustomerSignedFlag() == null) {
            quote.setCustomerSignedFlag(0);
        }
        fillCustomerSnapshot(quote);
        List<CrmQuoteLine> normalizedLines = prepareQuoteForSave(quote, lines);
        if (!StringUtils.hasText(quote.getQuoteNo())) {
            quote.setQuoteNo(Localize.nextNo(CrmConstants.NoPrefix.QUOTE));
        }
        if (quote.getOwnerId() == null) {
            quote.setOwnerId(UserContext.getUserId());
        }
        CrmQuoteTeamService.Initial initialTeam = quoteTeams.prepareCreate(quote);
        Localize.fillCommonAudit(quote, currentTenantId(), currentUserName(), now());
        boolean saved = save(quote);
        if (!saved || quote.getQuoteId() == null) {
            return false;
        }
        saveQuoteLines(quote.getQuoteId(), normalizedLines);
        quoteTeams.initialize(quote, initialTeam);
        return true;
    }

    @Override
    @Audit(name = "从商机一键生成报价单")
    @Transactional(rollbackFor = Exception.class)
    public CrmQuoteVO createQuoteFromOpportunity(Long opportunityId, Long priceBookId) {
        CrmOpportunity opportunity = opportunityAccess.read(opportunityId);
        if (CrmConstants.OpportunityStage.LOST.equals(opportunity.getStage())) {
            throw new CrmBusinessException("已输单商机不能生成报价单");
        }
        List<CrmOpportunityItem> items = opportunityItemMapper.selectByOpportunityId(CrmRecordSupport.tenantId(), opportunityId);
        CrmQuote quote = new CrmQuote();
        quote.setCustomerId(opportunity.getCustomerId());
        quote.setCustomerName(opportunity.getCustomerName());
        quote.setOpportunityId(opportunity.getOpportunityId());
        quote.setOpportunityName(opportunity.getOpportunityName());
        quote.setPriceBookId(priceBookId);
        quote.setQuoteName(opportunity.getOpportunityName() + " 报价单");
        quote.setCurrency("CNY");
        quote.setOwnerId(opportunity.getOwnerId());
        quote.setOwnerName(opportunity.getOwnerName());
        quote.setValidUntil(LocalDate.now().plusDays(30));
        quote.setStatus(CrmConstants.QuoteStatus.DRAFT);

        List<CrmQuoteLine> lines = new ArrayList<>();
        int sortNo = 1;
        for (CrmOpportunityItem item : items) {
            CrmQuoteLine line = new CrmQuoteLine();
            line.setSortNo(item.getSortNo() != null ? item.getSortNo() : sortNo);
            sortNo++;
            line.setProductId(item.getProductId());
            line.setProductNo(item.getProductNo());
            line.setProductName(item.getProductName());
            line.setSpec(item.getSpec());
            line.setUnit(item.getUnit());
            line.setQuantity(item.getQuantity() != null ? item.getQuantity() : BigDecimal.ONE);
            line.setDiscountRate(item.getDiscountRate() != null ? item.getDiscountRate() : new BigDecimal("100"));
            line.setTaxRate(item.getTaxRate() != null ? item.getTaxRate() : BigDecimal.ZERO);
            line.setRemark(item.getRemark());

            BigDecimal resolvedPrice = item.getUnitPrice();
            if (priceBookId != null && item.getProductId() != null) {
                CrmPriceBookEntry entry = priceBookEntryService.findByPriceBookAndProduct(priceBookId, item.getProductId());
                if (entry != null && "ACTIVE".equals(entry.getStatus())) {
                    resolvedPrice = entry.getListPrice();
                    if (entry.getMinDiscountRate() != null
                            && line.getDiscountRate().compareTo(entry.getMinDiscountRate()) < 0) {
                        throw new CrmBusinessException("产品 " + item.getProductName()
                                + " 折扣率低于价目表允许下限(" + entry.getMinDiscountRate() + "%)");
                    }
                }
            }
            line.setUnitPrice(resolvedPrice != null ? resolvedPrice : BigDecimal.ZERO);
            lines.add(line);
        }
        if (lines.isEmpty()) {
            quote.setTotalAmount(opportunity.getExpectedAmount() != null ? opportunity.getExpectedAmount() : BigDecimal.ZERO);
        }
        createQuote(quote, lines);
        return getQuoteDetail(quote.getQuoteId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新报价")
    public boolean updateQuote(CrmQuote quote, List<CrmQuoteLine> lines) {
        if (quote == null || quote.getQuoteId() == null) {
            throw new IllegalArgumentException("报价ID不能为空");
        }
        CrmQuote persisted = quoteAccess.lock(quote.getQuoteId());
        if (!CrmConstants.QuoteStatus.DRAFT.equals(persisted.getStatus())
                && !CrmConstants.QuoteStatus.REJECTED.equals(persisted.getStatus())) {
            throw new CrmBusinessException("仅草稿或已驳回报价允许修改明细与金额");
        }
        CrmRecordSupport.update(quote, persisted);
        quoteTeams.validateCurrency(persisted, quote);
        if (StringUtils.hasText(quote.getStatus()) && !Objects.equals(quote.getStatus(), persisted.getStatus())) {
            throw new CrmBusinessException("报价状态须通过对应业务操作变更");
        }
        quote.setStatus(persisted.getStatus());
        fillCustomerSnapshot(quote);
        List<CrmQuoteLine> normalizedLines = prepareQuoteForSave(quote, lines);
        DataScopeUtils.assertOwnership(persisted, CrmQuote::getOwnerId, "报价");
        quote.setTenantId(persisted.getTenantId());
        if (!StringUtils.hasText(quote.getQuoteNo())) {
            quote.setQuoteNo(persisted.getQuoteNo());
        }
        if (quote.getOwnerId() == null) {
            quote.setOwnerId(persisted.getOwnerId());
        }
        if (!StringUtils.hasText(quote.getOwnerName())) {
            quote.setOwnerName(persisted.getOwnerName());
        }
        quote.setInstanceId(persisted.getInstanceId());
        quote.setUpdateBy(currentUserName());
        quote.setUpdateTime(now());
        quoteTeams.synchronize(quote, persisted);
        boolean updated = updateById(quote);
        if (!updated) {
            throw new CrmBusinessException("报价已被修改，请刷新后重试");
        }
        replaceQuoteLines(quote.getQuoteId(), normalizedLines);
        return true;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean submitQuote(Long quoteId) {
        CrmQuote quote = getAccessibleQuote(quoteId);
        if (!CrmConstants.QuoteStatus.DRAFT.equals(quote.getStatus())
                && !CrmConstants.QuoteStatus.REJECTED.equals(quote.getStatus())) {
            throw new CrmBusinessException("只有草稿或已驳回报价可以提交审批");
        }

        creditService.check(quote.getCustomerId(), quote.getTotalAmount(), quote.getCurrency(), "CRM_QUOTE_SUBMIT", quoteId);
        quote.setStatus(CrmConstants.QuoteStatus.PENDING);
        quote.setUpdateBy(currentUserName());
        quote.setUpdateTime(now());

        boolean updated = updateById(quote);
        if (!updated) {
            return false;
        }

        CrmQuoteSubmittedEvent event = new CrmQuoteSubmittedEvent();
        event.setQuoteId(quoteId);
        event.setSubmittedAt(now());
        publishQuoteSubmittedEvent(quote, event);
        startQuoteWorkflowAfterCommit(quoteId);
        return true;
    }

    public void startQuoteWorkflow(CrmQuote quote) {
        CrmQuote current = baseMapper.selectById(quote.getQuoteId());
        if (current == null) {
            throw new IllegalStateException("CRM报价不存在: " + quote.getQuoteId());
        }
        if (StringUtils.hasText(current.getInstanceId())) {
            log.info("CRM 报价流程已存在，跳过启动: quoteId={}, instanceId={}",
                    current.getQuoteId(), current.getInstanceId());
            return;
        }
        InternalWorkflowStartDTO dto = new InternalWorkflowStartDTO();
        dto.setTenantId(current.getTenantId());
        dto.setProcessDefKey("quote_approval");
        dto.setBusinessKey("CRM_QUOTE:" + current.getQuoteId());
        dto.setStartUserId(current.getOwnerId());
        dto.setStartUserName(current.getOwnerName());
        Map<String, Object> variables = new HashMap<>();
        variables.put("quoteId", current.getQuoteId());
        variables.put("quoteNo", current.getQuoteNo());
        variables.put("quoteName", current.getQuoteName());
        variables.put("customerId", current.getCustomerId());
        variables.put("customerName", current.getCustomerName());
        variables.put("totalAmount", current.getTotalAmount());
        WorkflowCallbackConstants.applyCallbackMetadata(
                variables,
                CrmBusinessTypes.CRM_QUOTE,
                current.getQuoteId(),
                current.getQuoteNo(),
                "workflow:stream:approval-callback:crm"
        );
        dto.setVariables(variables);

        R<ProcessStartResult> result = remoteWorkflowService.startProcessInternal(dto);
        if (result == null || !result.isSuccess() || result.getData() == null) {
            throw new IllegalStateException("启动 CRM 报价流程失败: quoteId=" + current.getQuoteId()
                    + ", msg=" + (result == null ? "null" : result.getMsg()));
        }
        String instanceId = result.getData().requireInstanceId();
        if (!StringUtils.hasText(instanceId)) {
            throw new IllegalStateException("启动 CRM 报价流程未返回实例ID: quoteId=" + current.getQuoteId());
        }
        String operator = StringUtils.hasText(current.getOwnerName()) ? current.getOwnerName() : "event-consumer";
        baseMapper.bindInstanceIdIfBlank(current.getQuoteId(), instanceId, operator, now());
    }

    private void startQuoteWorkflowAfterCommit(Long quoteId) {
        Runnable task = () -> {
            try {
                CrmQuote quote = baseMapper.selectById(quoteId);
                if (quote != null) {
                    startQuoteWorkflow(quote);
                }
            } catch (Exception ex) {
                log.warn("提交后即时启动 CRM 报价流程失败，等待 Outbox 重试: quoteId={}", quoteId, ex);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    @Override
    @Audit(name = "发送已审批报价给客户")
    @Transactional(rollbackFor = Exception.class)
    public boolean sendQuote(Long quoteId) {
        CrmQuote quote = getAccessibleQuote(quoteId);
        if (!CrmConstants.QuoteStatus.APPROVED.equals(quote.getStatus())) {
            throw new CrmBusinessException("仅审批通过(APPROVED)的报价允许发送给客户，草稿或已驳回报价必须先提交审批");
        }
        quote.setStatus(CrmConstants.QuoteStatus.SENT);
        quote.setUpdateBy(currentUserName());
        quote.setUpdateTime(now());
        boolean updated = updateById(quote);
        if (updated) {
            crmCustomerService.refreshHealth(quote.getCustomerId());
        }
        return updated;
    }

    @Override
    @Audit(name = "确认客户接受报价并转合同")
    @Transactional(rollbackFor = Exception.class)
    public boolean acceptQuote(Long quoteId) {
        CrmQuote quote = getAccessibleQuote(quoteId);
        if (!CrmConstants.QuoteStatus.APPROVED.equals(quote.getStatus())
                && !CrmConstants.QuoteStatus.SENT.equals(quote.getStatus())
                && !CrmConstants.QuoteStatus.ACCEPTED.equals(quote.getStatus())) {
            throw new CrmBusinessException("仅已审批通过或已发送的报价允许接受");
        }
        if (quote.getContractId() == null) {
            createContractDraft(quoteId);
        }
        boolean updated = contractLinks.accept(quoteId);
        if (updated) {
            crmCustomerService.refreshHealth(quote.getCustomerId());
        }
        return updated;
    }

    @Override
    @Audit(name = "从已审批报价生成OA合同草稿")
    public Long createContractDraft(Long quoteId) {
        CrmQuote quote = getAccessibleQuote(quoteId);
        if (!CrmConstants.QuoteStatus.APPROVED.equals(quote.getStatus())
                && !CrmConstants.QuoteStatus.SENT.equals(quote.getStatus())
                && !CrmConstants.QuoteStatus.ACCEPTED.equals(quote.getStatus())) {
            throw new CrmBusinessException("仅审批通过(APPROVED)、已发送(SENT)或已接受(ACCEPTED)的报价允许转合同草稿");
        }
        if (quote.getContractId() != null) {
            return contractLinks.link(quoteId, quote.getContractId());
        }
        creditService.check(quote.getCustomerId(), quote.getTotalAmount(), quote.getCurrency(), "CRM_QUOTE_CONTRACT", quoteId);

        RemoteOaService.ContractDraftRequest request = new RemoteOaService.ContractDraftRequest();
        request.setContractName(StringUtils.hasText(quote.getQuoteName()) ? quote.getQuoteName() : "CRM报价转合同");
        request.setCounterpartyName(quote.getCustomerName());
        request.setContractType("SALES");
        request.setAmount(quote.getTotalAmount());
        request.setCurrency(quote.getCurrency());
        request.setOwnerId(quote.getOwnerId());
        request.setOwnerName(quote.getOwnerName());
        request.setCustomerId(quote.getCustomerId());
        request.setCustomerName(quote.getCustomerName());
        request.setSourceType("CRM_QUOTE");
        request.setSourceId(quote.getQuoteId());
        request.setSourceVersion(quote.getVersion());
        List<CrmQuoteLine> quoteLines = listQuoteLines(quoteId);
        List<RemoteOaService.ContractDraftLine> draftLines = new ArrayList<>();
        StringBuilder remarkBuilder = new StringBuilder("由CRM报价 " + quote.getQuoteNo() + " 生成");
        if (quoteLines != null && !quoteLines.isEmpty()) {
            remarkBuilder.append("\n【产品明细】");
            int idx = 1;
            for (CrmQuoteLine line : quoteLines) {
                if (line == null) {
                    continue;
                }
                RemoteOaService.ContractDraftLine draftLine = new RemoteOaService.ContractDraftLine();
                draftLine.setProductNo(line.getProductNo());
                draftLine.setProductName(line.getProductName());
                draftLine.setSpec(line.getSpec());
                draftLine.setUnit(line.getUnit());
                draftLine.setQuantity(line.getQuantity());
                draftLine.setUnitPrice(line.getUnitPrice());
                draftLine.setDiscountRate(line.getDiscountRate());
                draftLine.setLineAmount(line.getLineAmount());
                draftLines.add(draftLine);

                if (idx > 1) {
                    remarkBuilder.append("；");
                }
                remarkBuilder.append(idx++).append(".")
                        .append(StringUtils.hasText(line.getProductName()) ? line.getProductName() : "未命名产品");
                if (StringUtils.hasText(line.getSpec())) {
                    remarkBuilder.append("(").append(line.getSpec()).append(")");
                }
                if (line.getQuantity() != null) {
                    remarkBuilder.append(" x ").append(line.getQuantity().stripTrailingZeros().toPlainString());
                    if (StringUtils.hasText(line.getUnit())) {
                        remarkBuilder.append(line.getUnit());
                    }
                }
                if (line.getLineAmount() != null) {
                    remarkBuilder.append(" = ").append(line.getLineAmount().toPlainString());
                }
            }
        }
        String remark = remarkBuilder.toString();
        request.setRemark(remark.length() > 1900 ? remark.substring(0, 1900) : remark);
        request.setLines(draftLines);

        R<Long> response = remoteOaService.createContract("true", "cloudflow-service-crm", request);
        if (response == null || !response.isSuccess()) {
            throw new CrmBusinessException(response != null ? response.getMsg() : "生成合同草稿失败");
        }
        Long contractId = response.getData();
        if (contractId == null) {
            throw new CrmBusinessException("OA 合同草稿返回ID为空");
        }
        return contractLinks.link(quoteId, contractId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean expireQuote(Long quoteId) {
        CrmQuote quote = getAccessibleQuote(quoteId);
        if (CrmConstants.QuoteStatus.ACCEPTED.equals(quote.getStatus())) {
            throw new CrmBusinessException("已接受报价不能设为过期");
        }
        quote.setStatus(CrmConstants.QuoteStatus.EXPIRED);
        quote.setUpdateBy(currentUserName());
        quote.setUpdateTime(now());
        boolean updated = updateById(quote);
        if (updated) {
            crmCustomerService.refreshHealth(quote.getCustomerId());
        }
        return updated;
    }

    @Override
    @Audit(name = "创建报价修订版本")
    @Transactional(rollbackFor = Exception.class)
    public CrmQuoteVO reviseQuote(Long quoteId) {
        CrmQuote source = getAccessibleQuote(quoteId);
        List<CrmQuoteLine> sourceLines = listQuoteLines(quoteId);
        Long rootId = source.getParentQuoteId() != null ? source.getParentQuoteId() : source.getQuoteId();
        Integer maxRev = baseMapper.selectMaxRevisionNo(currentTenantId(), rootId);
        int nextRevision = (maxRev == null ? 1 : maxRev) + 1;
        String baseNo = source.getQuoteNo() == null ? Localize.nextNo(CrmConstants.NoPrefix.QUOTE)
                : source.getQuoteNo().replaceFirst("-V\\d+$", "");

        CrmQuote revised = new CrmQuote();
        revised.setParentQuoteId(rootId);
        revised.setRevisionNo(nextRevision);
        revised.setQuoteNo(baseNo + "-V" + nextRevision);
        revised.setCustomerId(source.getCustomerId());
        revised.setCustomerName(source.getCustomerName());
        revised.setOpportunityId(source.getOpportunityId());
        revised.setOpportunityName(source.getOpportunityName());
        revised.setPriceBookId(source.getPriceBookId());
        revised.setQuoteName(source.getQuoteName());
        revised.setCurrency(source.getCurrency());
        revised.setValidUntil(source.getValidUntil() != null && !source.getValidUntil().isBefore(LocalDate.now())
                ? source.getValidUntil() : LocalDate.now().plusDays(30));
        revised.setOwnerId(source.getOwnerId());
        revised.setOwnerName(source.getOwnerName());
        revised.setRemark(source.getRemark());
        revised.setCustomerSignedFlag(0);

        List<CrmQuoteLine> clonedLines = new ArrayList<>();
        for (CrmQuoteLine line : sourceLines) {
            CrmQuoteLine copy = new CrmQuoteLine();
            copy.setSortNo(line.getSortNo());
            copy.setProductId(line.getProductId());
            copy.setProductNo(line.getProductNo());
            copy.setProductName(line.getProductName());
            copy.setCategory(line.getCategory());
            copy.setSpec(line.getSpec());
            copy.setUnit(line.getUnit());
            copy.setQuantity(line.getQuantity());
            copy.setUnitPrice(line.getUnitPrice());
            copy.setDiscountRate(line.getDiscountRate());
            copy.setTaxRate(line.getTaxRate());
            copy.setRemark(line.getRemark());
            clonedLines.add(copy);
        }
        if (clonedLines.isEmpty()) {
            revised.setTotalAmount(source.getTotalAmount());
            revised.setTaxAmount(source.getTaxAmount());
        }
        createQuote(revised, clonedLines);
        return getQuoteDetail(revised.getQuoteId());
    }

    @Override
    public CrmQuoteDiffVO diffQuotes(Long baseQuoteId, Long targetQuoteId) {
        CrmQuote base = getAccessibleQuote(baseQuoteId);
        CrmQuote target = getAccessibleQuote(targetQuoteId);
        List<CrmQuoteLine> baseLines = listQuoteLines(baseQuoteId);
        List<CrmQuoteLine> targetLines = listQuoteLines(targetQuoteId);
        return buildQuoteDiff(base, baseLines, target, targetLines);
    }

    public static CrmQuoteDiffVO buildQuoteDiff(CrmQuote base, List<CrmQuoteLine> baseLines,
                                                CrmQuote target, List<CrmQuoteLine> targetLines) {
        CrmQuoteDiffVO diff = new CrmQuoteDiffVO();
        diff.setBaseQuoteId(base.getQuoteId());
        diff.setBaseQuoteNo(base.getQuoteNo());
        diff.setBaseRevisionNo(base.getRevisionNo() == null ? 1 : base.getRevisionNo());
        BigDecimal baseAmt = base.getTotalAmount() == null ? BigDecimal.ZERO : base.getTotalAmount();
        BigDecimal targetAmt = target.getTotalAmount() == null ? BigDecimal.ZERO : target.getTotalAmount();
        BigDecimal baseTax = base.getTaxAmount() == null ? BigDecimal.ZERO : base.getTaxAmount();
        BigDecimal targetTax = target.getTaxAmount() == null ? BigDecimal.ZERO : target.getTaxAmount();
        diff.setBaseTotalAmount(baseAmt);
        diff.setTargetQuoteId(target.getQuoteId());
        diff.setTargetQuoteNo(target.getQuoteNo());
        diff.setTargetRevisionNo(target.getRevisionNo() == null ? 1 : target.getRevisionNo());
        diff.setTargetTotalAmount(targetAmt);
        diff.setAmountDelta(targetAmt.subtract(baseAmt));
        diff.setTaxDelta(targetTax.subtract(baseTax));

        Map<String, CrmQuoteLine> baseMap = new java.util.LinkedHashMap<>();
        if (baseLines != null) {
            for (CrmQuoteLine line : baseLines) {
                baseMap.put(quoteLineKey(line), line);
            }
        }
        Map<String, CrmQuoteLine> targetMap = new java.util.LinkedHashMap<>();
        if (targetLines != null) {
            for (CrmQuoteLine line : targetLines) {
                targetMap.put(quoteLineKey(line), line);
            }
        }

        java.util.Set<String> keys = new java.util.LinkedHashSet<>();
        keys.addAll(baseMap.keySet());
        keys.addAll(targetMap.keySet());

        List<CrmQuoteDiffVO.LineDiff> lineDiffs = new ArrayList<>();
        for (String key : keys) {
            CrmQuoteLine oldLine = baseMap.get(key);
            CrmQuoteLine newLine = targetMap.get(key);
            CrmQuoteDiffVO.LineDiff ld = new CrmQuoteDiffVO.LineDiff();
            if (oldLine == null) {
                ld.setProductId(newLine.getProductId());
                ld.setProductName(newLine.getProductName());
                ld.setChangeType("ADDED");
                ld.setNewQuantity(newLine.getQuantity());
                ld.setNewUnitPrice(newLine.getUnitPrice());
                ld.setNewDiscountRate(newLine.getDiscountRate());
                ld.setNewLineAmount(newLine.getLineAmount());
            } else if (newLine == null) {
                ld.setProductId(oldLine.getProductId());
                ld.setProductName(oldLine.getProductName());
                ld.setChangeType("REMOVED");
                ld.setOldQuantity(oldLine.getQuantity());
                ld.setOldUnitPrice(oldLine.getUnitPrice());
                ld.setOldDiscountRate(oldLine.getDiscountRate());
                ld.setOldLineAmount(oldLine.getLineAmount());
            } else {
                ld.setProductId(newLine.getProductId() != null ? newLine.getProductId() : oldLine.getProductId());
                ld.setProductName(StringUtils.hasText(newLine.getProductName()) ? newLine.getProductName() : oldLine.getProductName());
                ld.setOldQuantity(oldLine.getQuantity());
                ld.setNewQuantity(newLine.getQuantity());
                ld.setOldUnitPrice(oldLine.getUnitPrice());
                ld.setNewUnitPrice(newLine.getUnitPrice());
                ld.setOldDiscountRate(oldLine.getDiscountRate());
                ld.setNewDiscountRate(newLine.getDiscountRate());
                ld.setOldLineAmount(oldLine.getLineAmount());
                ld.setNewLineAmount(newLine.getLineAmount());
                boolean same = sameDecimal(oldLine.getQuantity(), newLine.getQuantity())
                        && sameDecimal(oldLine.getUnitPrice(), newLine.getUnitPrice())
                        && sameDecimal(oldLine.getDiscountRate(), newLine.getDiscountRate())
                        && sameDecimal(oldLine.getLineAmount(), newLine.getLineAmount());
                ld.setChangeType(same ? "UNCHANGED" : "MODIFIED");
            }
            lineDiffs.add(ld);
        }
        diff.setLineDiffs(lineDiffs);
        return diff;
    }

    private static String quoteLineKey(CrmQuoteLine line) {
        if (line.getProductId() != null) {
            return "P:" + line.getProductId();
        }
        return "N:" + (line.getProductName() == null ? "" : line.getProductName().trim());
    }

    private static boolean sameDecimal(BigDecimal left, BigDecimal right) {
        if (left == null && right == null) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        return left.compareTo(right) == 0;
    }

    @Override
    public byte[] renderQuotePdf(Long quoteId) {
        CrmQuoteVO detail = getQuoteDetail(quoteId);
        String html = buildQuoteHtml(detail);
        try {
            return HtmlToPdfSupport.render(html, null);
        } catch (Exception ex) {
            throw new CrmBusinessException("报价单PDF生成失败：" + ex.getMessage());
        }
    }

    public static String buildQuoteHtml(CrmQuoteVO detail) {
        StringBuilder sb = new StringBuilder();
        sb.append("<html><head><meta charset=\"UTF-8\"/><style>")
                .append("body{font-family:sans-serif;font-size:12px;color:#1f2937;padding:24px;}")
                .append("h1{font-size:20px;margin:0 0 8px 0;color:#111827;}")
                .append(".meta{margin-bottom:16px;line-height:1.8;}")
                .append("table{width:100%;border-collapse:collapse;margin-top:12px;}")
                .append("th,td{border:1px solid #d1d5db;padding:6px 8px;text-align:left;}")
                .append("th{background:#f3f4f6;font-weight:bold;}")
                .append(".num{text-align:right;}")
                .append(".summary{margin-top:16px;text-align:right;font-size:13px;line-height:1.8;}")
                .append(".sign{margin-top:28px;border-top:1px dashed #9ca3af;padding-top:12px;}")
                .append("</style></head><body>");
        sb.append("<h1>COMMERCIAL QUOTATION / 报价单</h1>");
        sb.append("<div class=\"meta\">")
                .append("Quote No: ").append(escapeHtml(detail.getQuoteNo()))
                .append(" (V").append(detail.getRevisionNo() == null ? 1 : detail.getRevisionNo()).append(")<br/>")
                .append("Quote Name: ").append(escapeHtml(detail.getQuoteName())).append("<br/>")
                .append("Customer: ").append(escapeHtml(detail.getCustomerName())).append("<br/>")
                .append("Currency: ").append(escapeHtml(detail.getCurrency() == null ? "CNY" : detail.getCurrency()))
                .append(" | Valid Until: ").append(detail.getValidUntil() == null ? "-" : detail.getValidUntil().toString())
                .append("</div>");
        sb.append("<table><thead><tr>")
                .append("<th>#</th><th>Product</th><th>Spec</th><th class=\"num\">Qty</th>")
                .append("<th class=\"num\">Unit Price</th><th class=\"num\">Discount%</th><th class=\"num\">Amount</th>")
                .append("</tr></thead><tbody>");
        List<CrmQuoteLineVO> lines = detail.getLines() != null ? detail.getLines() : List.of();
        int idx = 1;
        for (CrmQuoteLineVO line : lines) {
            sb.append("<tr>")
                    .append("<td>").append(idx++).append("</td>")
                    .append("<td>").append(escapeHtml(line.getProductName())).append("</td>")
                    .append("<td>").append(escapeHtml(line.getSpec())).append("</td>")
                    .append("<td class=\"num\">").append(line.getQuantity() == null ? "1" : line.getQuantity().stripTrailingZeros().toPlainString()).append("</td>")
                    .append("<td class=\"num\">").append(line.getUnitPrice() == null ? "0.00" : line.getUnitPrice().toPlainString()).append("</td>")
                    .append("<td class=\"num\">").append(line.getDiscountRate() == null ? "100" : line.getDiscountRate().stripTrailingZeros().toPlainString()).append("%</td>")
                    .append("<td class=\"num\">").append(line.getLineAmount() == null ? "0.00" : line.getLineAmount().toPlainString()).append("</td>")
                    .append("</tr>");
        }
        sb.append("</tbody></table>");
        sb.append("<div class=\"summary\">")
                .append("Tax: ").append(detail.getTaxAmount() == null ? "0.00" : detail.getTaxAmount().toPlainString()).append("<br/>")
                .append("<strong>Total Amount: ").append(detail.getTotalAmount() == null ? "0.00" : detail.getTotalAmount().toPlainString()).append("</strong>")
                .append("</div>");
        sb.append("<div class=\"sign\">")
                .append("Customer Sign-Off: ")
                .append(Integer.valueOf(1).equals(detail.getCustomerSignedFlag())
                        ? escapeHtml(detail.getCustomerSignedBy()) + " (" + detail.getCustomerSignedTime() + ")"
                        : "Pending Signature")
                .append("</div>");
        sb.append("</body></html>");
        return sb.toString();
    }

    private static String escapeHtml(String value) {
        if (value == null) {
            return "-";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    @Override
    @Audit(name = "客户线上签收确认报价")
    @Transactional(rollbackFor = Exception.class)
    public CrmQuoteVO signOffQuote(Long quoteId, String signerName, String remark) {
        if (!StringUtils.hasText(signerName)) {
            throw new IllegalArgumentException("客户签收人姓名不能为空");
        }
        CrmQuote quote = getAccessibleQuote(quoteId);
        if (!CrmConstants.QuoteStatus.APPROVED.equals(quote.getStatus())
                && !CrmConstants.QuoteStatus.SENT.equals(quote.getStatus())
                && !CrmConstants.QuoteStatus.ACCEPTED.equals(quote.getStatus())) {
            throw new CrmBusinessException("仅已审批、已发送或已接受的报价支持客户签收确认");
        }
        quote.setCustomerSignedFlag(1);
        quote.setCustomerSignedBy(signerName.trim());
        quote.setCustomerSignedTime(now());
        if (StringUtils.hasText(remark)) {
            String nextRemark = StringUtils.hasText(quote.getRemark())
                    ? quote.getRemark() + "；客户签收：" + remark.trim()
                    : "客户签收：" + remark.trim();
            quote.setRemark(nextRemark.length() > 500 ? nextRemark.substring(0, 500) : nextRemark);
        }
        quote.setUpdateBy(currentUserName());
        quote.setUpdateTime(now());
        CrmRecordSupport.saved(updateById(quote) ? 1 : 0);
        crmCustomerService.refreshHealth(quote.getCustomerId());
        return getQuoteDetail(quoteId);
    }

    @Transactional(rollbackFor = Exception.class)
    public int expireDueQuotes() {
        List<CrmQuote> dueQuotes = baseMapper.selectDueQuotesForExpire(LocalDate.now());
        int expired = 0;
        for (CrmQuote quote : dueQuotes) {
            quote.setStatus(CrmConstants.QuoteStatus.EXPIRED);
            quote.setUpdateBy("system");
            quote.setUpdateTime(now());
            if (updateById(quote)) {
                crmCustomerService.refreshHealth(quote.getCustomerId());
                expired++;
            }
        }
        return expired;
    }

    private List<CrmQuoteLine> prepareQuoteForSave(CrmQuote quote, List<CrmQuoteLine> lines) {
        validate(quote);
        List<CrmQuoteLine> normalizedLines = normalizeQuoteLines(lines, quote.getPriceBookId());
        quote.setTotalAmount(sumLineAmount(normalizedLines, quote.getTotalAmount()));
        quote.setTaxAmount(sumTaxAmount(normalizedLines, quote.getTaxAmount()));
        return normalizedLines;
    }

    private void validate(CrmQuote quote) {
        if (quote == null) {
            throw new IllegalArgumentException("报价不能为空");
        }
        if (quote.getCustomerId() == null) {
            throw new IllegalArgumentException("客户ID不能为空");
        }
        if (!StringUtils.hasText(quote.getQuoteName())) {
            throw new IllegalArgumentException("报价名称不能为空");
        }
        if (!StringUtils.hasText(quote.getCurrency())) {
            quote.setCurrency("CNY");
        }
        if (!StringUtils.hasText(quote.getStatus())) {
            quote.setStatus(CrmConstants.QuoteStatus.DRAFT);
        }
    }

    private List<CrmQuoteLine> normalizeQuoteLines(List<CrmQuoteLine> lines, Long priceBookId) {
        if (lines == null || lines.isEmpty()) {
            return new ArrayList<>();
        }
        List<CrmQuoteLine> normalized = new ArrayList<>();
        int sortNo = 1;
        for (CrmQuoteLine line : lines) {
            if (line == null) {
                continue;
            }
            applyLineDefaults(line, sortNo++);
            fillProductSnapshot(line, priceBookId);
            if (!StringUtils.hasText(line.getProductName())) {
                throw new IllegalArgumentException("报价行产品名称不能为空");
            }
            normalized.add(line);
        }
        return normalized;
    }

    private void applyLineDefaults(CrmQuoteLine line, int sortNo) {
        line.setSortNo(line.getSortNo() == null ? sortNo : line.getSortNo());
        if (line.getQuantity() == null) {
            line.setQuantity(BigDecimal.ONE);
        }
        if (line.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("报价行数量必须大于0");
        }
        if (line.getUnitPrice() == null) {
            line.setUnitPrice(BigDecimal.ZERO);
        }
        if (line.getDiscountRate() == null) {
            line.setDiscountRate(resolveTieredVolumeDiscount(line.getQuantity()));
        }
        if (line.getDiscountRate().compareTo(BigDecimal.ZERO) <= 0
                || line.getDiscountRate().compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("报价折扣率必须在 (0, 100] 区间内");
        }
        if (line.getTaxRate() == null) {
            line.setTaxRate(BigDecimal.ZERO);
        }
        line.setLineAmount(calcLineAmount(line));
        line.setTaxAmount(calcTaxAmount(line));
    }

    public static BigDecimal resolveTieredVolumeDiscount(BigDecimal quantity) {
        if (quantity == null) {
            return new BigDecimal("100");
        }
        if (quantity.compareTo(new BigDecimal("100")) >= 0) {
            return new BigDecimal("90");
        }
        if (quantity.compareTo(new BigDecimal("50")) >= 0) {
            return new BigDecimal("95");
        }
        return new BigDecimal("100");
    }

    private BigDecimal calcLineAmount(CrmQuoteLine line) {
        BigDecimal quantity = line.getQuantity() == null ? BigDecimal.ONE : line.getQuantity();
        BigDecimal unitPrice = line.getUnitPrice() == null ? BigDecimal.ZERO : line.getUnitPrice();
        BigDecimal discountRate = line.getDiscountRate() == null ? new BigDecimal("100") : line.getDiscountRate();
        return unitPrice.multiply(quantity)
                .multiply(discountRate)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal calcTaxAmount(CrmQuoteLine line) {
        BigDecimal lineAmount = line.getLineAmount() == null ? calcLineAmount(line) : line.getLineAmount();
        BigDecimal taxRate = line.getTaxRate() == null ? BigDecimal.ZERO : line.getTaxRate();
        return lineAmount.multiply(taxRate)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal sumLineAmount(List<CrmQuoteLine> lines, BigDecimal fallback) {
        if (lines == null || lines.isEmpty()) {
            return fallback == null ? BigDecimal.ZERO : fallback;
        }
        BigDecimal total = BigDecimal.ZERO;
        for (CrmQuoteLine line : lines) {
            total = total.add(line.getLineAmount() == null ? BigDecimal.ZERO : line.getLineAmount());
        }
        return total;
    }

    private BigDecimal sumTaxAmount(List<CrmQuoteLine> lines, BigDecimal fallback) {
        if (lines == null || lines.isEmpty()) {
            return fallback == null ? BigDecimal.ZERO : fallback;
        }
        BigDecimal total = BigDecimal.ZERO;
        for (CrmQuoteLine line : lines) {
            total = total.add(line.getTaxAmount() == null ? BigDecimal.ZERO : line.getTaxAmount());
        }
        return total;
    }

    private void fillProductSnapshot(CrmQuoteLine line, Long priceBookId) {
        if (line.getProductId() == null) {
            return;
        }
        if (priceBookId != null) {
            CrmPriceBookEntry entry = priceBookEntryService.findByPriceBookAndProduct(priceBookId, line.getProductId());
            if (entry != null && "ACTIVE".equals(entry.getStatus())) {
                if (line.getUnitPrice() == null || BigDecimal.ZERO.compareTo(line.getUnitPrice()) == 0) {
                    line.setUnitPrice(entry.getListPrice());
                }
                if (entry.getMinDiscountRate() != null
                        && line.getDiscountRate() != null
                        && line.getDiscountRate().compareTo(entry.getMinDiscountRate()) < 0) {
                    throw new CrmBusinessException("产品折扣率(" + line.getDiscountRate()
                            + "%)低于价目表允许下限(" + entry.getMinDiscountRate() + "%)");
                }
            }
        }
        CrmProduct product = productMapper.selectById(line.getProductId());
        if (product == null || !CrmConstants.DelFlag.NORMAL.equals(product.getDeleted())) {
            return;
        }
        if (!StringUtils.hasText(line.getProductNo())) {
            line.setProductNo(product.getProductNo());
        }
        if (!StringUtils.hasText(line.getProductName())) {
            line.setProductName(product.getProductName());
        }
        if (!StringUtils.hasText(line.getCategory())) {
            line.setCategory(product.getCategory());
        }
        if (!StringUtils.hasText(line.getSpec())) {
            line.setSpec(product.getSpec());
        }
        if (!StringUtils.hasText(line.getUnit())) {
            line.setUnit(product.getUnit());
        }
        if (line.getUnitPrice() == null || BigDecimal.ZERO.compareTo(line.getUnitPrice()) == 0) {
            line.setUnitPrice(product.getStandardPrice() == null ? BigDecimal.ZERO : product.getStandardPrice());
        }
        line.setLineAmount(calcLineAmount(line));
        line.setTaxAmount(calcTaxAmount(line));
    }

    private void saveQuoteLines(Long quoteId, List<CrmQuoteLine> lines) {
        if (lines == null || lines.isEmpty()) {
            return;
        }
        for (CrmQuoteLine line : lines) {
            CrmRecordSupport.create(line, "quoteLineId");
            line.setQuoteId(quoteId);
            CrmRecordSupport.saved(quoteLineMapper.insert(line));
        }
    }

    private void replaceQuoteLines(Long quoteId, List<CrmQuoteLine> lines) {
        quoteLineMapper.softDeleteByQuoteId(CrmRecordSupport.tenantId(), quoteId, CrmRecordSupport.userName());
        saveQuoteLines(quoteId, lines);
    }

    private List<CrmQuoteLine> listQuoteLines(Long quoteId) {
        return quoteLineMapper.selectByQuoteId(CrmRecordSupport.tenantId(), quoteId);
    }

    private void fillCustomerSnapshot(CrmQuote quote) {
        if (quote == null || quote.getCustomerId() == null) {
            return;
        }
        CrmCustomer customer = crmCustomerService.getAccessibleCustomer(quote.getCustomerId());
        quote.setCustomerName(customer.getCustomerName());
    }

    private void publishQuoteSubmittedEvent(CrmQuote quote, CrmQuoteSubmittedEvent event) {
        try {
            BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                    .eventType("CRM_QUOTE_SUBMITTED")
                    .sourceModule("cloudflow-crm")
                    .sourceId(quote.getQuoteId())
                    .tenantId(quote.getTenantId())
                    .payload(objectMapper.writeValueAsString(event))
                    .build();
            outboxPublisher.publish(envelope);
        } catch (Exception e) {
            throw new IllegalStateException("CRM报价提交流程事件发布失败", e);
        }
    }
}
