package com.cloudflow.crm.service.deal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.utils.IdUtils;
import com.cloudflow.common.event.contract.ContractPerformanceSource;
import com.cloudflow.common.event.contract.ContractPerformanceSourceCodec;
import com.cloudflow.common.event.contract.ContractPerformanceSourceCodec.Decoded;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxEvent;
import com.cloudflow.common.event.outbox.OutboxEventMapper;
import com.cloudflow.crm.constant.CrmConstants;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmDealEvent;
import com.cloudflow.crm.domain.CrmReceivable;
import com.cloudflow.crm.exception.CrmBusinessException;
import com.cloudflow.crm.mapper.CrmContractPerformanceMapper;
import com.cloudflow.crm.mapper.CrmCustomerMapper;
import com.cloudflow.crm.mapper.CrmReceivableMapper;
import com.cloudflow.crm.service.impl.CrmRecordSupport;
import com.cloudflow.crm.service.remote.CrmOaSupportHelper;
import com.cloudflow.crm.service.remote.RemoteOaCrmClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class CrmContractPerformanceService {
    private final OutboxEventMapper outbox;
    private final CrmContractPerformanceMapper contracts;
    private final CrmOaSupportHelper oaSupport;
    private final CrmReceivableMapper receivableMapper;
    private final CrmCustomerMapper customerMapper;
    private final CrmDealLedgerService ledger;
    private final ObjectMapper json;

    @Audit(name = "按OA持久来源同步合同业绩", highRisk = true)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void synchronize(String eventId) {
        apply(persisted(eventId));
    }

    @Audit(name = "消费已生效合同业绩来源", highRisk = true)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void consume(BusinessEventEnvelope envelope) {
        if (envelope == null) {
            throw invalid("合同来源消息不能为空");
        }
        Decoded persisted = persisted(envelope.getEventId());
        if (!json.valueToTree(persisted.envelope()).equals(json.valueToTree(envelope))) {
            throw invalid("合同消息与持久来源不一致");
        }
        apply(persisted);
    }

    private void apply(Decoded received) {
        RemoteOaCrmClient.ContractVO contract = oaSupport.getContract(received.source().getContractId());
        if (contract == null || !Objects.equals(contract.getTenantId(), received.source().getTenantId())
                || !Objects.equals(contract.getCustomerId(), received.source().getCustomerId())
                || !Objects.equals(contract.getCurrency(), received.source().getCurrency())
                || !Objects.equals(contract.getContractType(), received.source().getContractType())
                || !Objects.equals(contract.getInstanceId(), received.source().getApprovalInstanceId())
                || !Objects.equals(contract.getStartDate(), received.source().getStartDate())
                || !Objects.equals(contract.getEndDate(), received.source().getEndDate())
                || !Integer.valueOf(1).equals(contract.getSignedFlag())
                || contract.getOurSigneeId() == null || contract.getOurSignTime() == null
                || contract.getCounterpartySignee() == null || contract.getCounterpartySignTime() == null
                || contract.getSignedFileUrl() == null
                || contract.getVersion() == null || contract.getVersion() < received.source().getContractVersion()) {
            throw invalid("合同来源与真实合同、客户、币种或版本不一致");
        }
        if (!Objects.equals(received.source().getSignedEvidenceDigest(), ContractPerformanceSource.signatureDigest(
                contract.getOurSigneeId(), contract.getOurSignTime(), contract.getCounterpartySignee(),
                contract.getCounterpartySignTime(), contract.getSignedFileUrl(), json))) {
            throw invalid("合同业绩来源与真实双方签署依据不一致");
        }
        List<Decoded> chain = new ArrayList<>();
        Decoded cursor = received;
        chain.add(cursor);
        while (cursor.source().getPreviousEventId() != null) {
            Decoded previous = persisted(cursor.source().getPreviousEventId());
            try {
                ContractPerformanceSourceCodec.transition(previous, cursor, json);
            } catch (IllegalArgumentException failure) {
                throw invalid(failure.getMessage());
            }
            chain.add(previous);
            cursor = previous;
        }
        Collections.reverse(chain);
        Decoded previous = null;
        for (Decoded entry : chain) {
            record(previous, entry, contract);
            previous = entry;
        }
    }

    private void record(Decoded previous, Decoded decoded, RemoteOaCrmClient.ContractVO contract) {
        ContractPerformanceSource source = decoded.source();
        ObjectNode evidence = json.createObjectNode()
                .put("sourceEventId", source.eventId())
                .put("sourceDigest", decoded.envelope().getPayloadDigest());
        evidence.set("contract", json.valueToTree(source));
        if (previous != null) {
            CrmDealEvent original = CrmRecordSupport.require(ledger.find(previous.source().factKey()), "合同前序原事实不存在");
            ledger.reverse(new CrmDealLedgerService.Reversal(original.getEventId(), source.reversalKey(), source.getOccurredTime(),
                    ContractPerformanceSource.SERVICE, source.getContractVersion(),
                    "REVERSE".equals(source.getOperation()) ? "合同取消或终止" : "合同金额更正", evidence));
        }
        if (!"REVERSE".equals(source.getOperation())) {
            List<CrmDealPolicy.Member> members = source.getMembers().stream()
                    .map(member -> new CrmDealPolicy.Member(member.userId(), member.employeeId(),
                            member.name(), member.deptId(), member.role(), member.percentage(), null))
                    .toList();
            ledger.append(new CrmDealLedgerService.Fact(source.factKey(), "CONTRACT", "CONTRACT", source.getContractId(),
                    source.getCustomerId(), source.getAmount(), source.getCurrency(), source.getOccurredTime(),
                    source.getTeamVersion(), ContractPerformanceSource.SERVICE, source.getContractVersion(), evidence, false),
                    members);
            ensureDefaultReceivablePlan(source, contract);
        }
    }

    private void ensureDefaultReceivablePlan(ContractPerformanceSource source, RemoteOaCrmClient.ContractVO contract) {
        if (source.getContractId() == null || source.getCustomerId() == null
                || source.getAmount() == null || source.getAmount().signum() <= 0) {
            return;
        }
        Long tenantId = source.getTenantId() != null ? source.getTenantId() : CrmRecordSupport.tenantId();
        Long existingCount = contracts.countReceivablesByContract(tenantId, source.getContractId());
        if (existingCount != null && existingCount > 0) {
            return;
        }
        BigDecimal plannedAmount = CrmDealPolicy.money(source.getAmount());
        String currency = CrmDealPolicy.currency(source.getCurrency());
        LocalDate dueDate = source.getEndDate() != null ? source.getEndDate() : LocalDate.now().plusDays(30);

        Long ownerId = contract.getOwnerId();
        String ownerName = contract.getOwnerName();
        if (source.getMembers() != null) {
            for (ContractPerformanceSource.Member member : source.getMembers()) {
                if (member != null && "OWNER".equals(member.role()) && member.userId() != null) {
                    ownerId = member.userId();
                    if (StringUtils.hasText(member.name())) {
                        ownerName = member.name();
                    }
                    break;
                }
            }
        }

        String customerName = contract.getCustomerName();
        if (!StringUtils.hasText(customerName)) {
            CrmCustomer customer = customerMapper.selectById(source.getCustomerId());
            if (customer != null && Objects.equals(customer.getTenantId(), tenantId)) {
                customerName = customer.getCustomerName();
            }
        }

        String baseName = StringUtils.hasText(contract.getContractName())
                ? contract.getContractName().trim() + "-默认回款计划"
                : "合同#" + source.getContractId() + "-默认回款计划";
        String receivableName = baseName.length() > 120 ? baseName.substring(0, 120) : baseName;

        CrmReceivable plan = new CrmReceivable();
        plan.setCustomerId(source.getCustomerId());
        plan.setCustomerName(customerName);
        plan.setContractId(source.getContractId());
        plan.setContractNo(contract.getContractNo());
        plan.setReceivableNo(CrmConstants.NoPrefix.RECEIVABLE + IdUtils.simpleUUID());
        plan.setReceivableName(receivableName);
        plan.setPlannedAmount(plannedAmount);
        plan.setReceivedAmount(BigDecimal.ZERO.setScale(2));
        plan.setOutstandingAmount(plannedAmount);
        plan.setDueDate(dueDate);
        plan.setInvoiceStatus(CrmConstants.InvoiceStatus.NONE);
        plan.setOwnerId(ownerId);
        plan.setOwnerName(ownerName);
        plan.setStatus(CrmConstants.ReceivableStatus.PLANNED);
        plan.setRemark("OA合同生效自动生成回款计划(币种:" + currency + ")");
        CrmRecordSupport.create(plan, "receivableId");
        plan.setTenantId(tenantId);
        CrmRecordSupport.saved(receivableMapper.insert(plan));
    }

    private Decoded persisted(String eventId) {
        if (eventId == null || !eventId.matches("[0-9a-f-]{36}")) {
            throw invalid("合同同步须提供真实持久来源编号");
        }
        OutboxEvent stored = outbox.selectOne(new LambdaQueryWrapper<OutboxEvent>()
                .eq(OutboxEvent::getTenantId, CrmRecordSupport.tenantId())
                .eq(OutboxEvent::getEventId, eventId));
        try {
            return ContractPerformanceSourceCodec.decode(stored, CrmRecordSupport.tenantId(), json);
        } catch (IllegalArgumentException failure) {
            throw invalid(failure.getMessage());
        }
    }

    private static CrmBusinessException invalid(String message) {
        return new CrmBusinessException(message);
    }
}
