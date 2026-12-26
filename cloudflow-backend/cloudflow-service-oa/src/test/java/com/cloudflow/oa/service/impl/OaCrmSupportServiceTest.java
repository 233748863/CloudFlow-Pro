package com.cloudflow.oa.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.datascope.DataScopeHandle;
import com.cloudflow.oa.mapper.OaContractMapper;
import com.cloudflow.oa.mapper.OaInvoiceReceiptMapper;
import com.cloudflow.oa.service.remote.OaCrmQueryClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OaCrmSupportServiceTest {

    @Test
    void lockedCurrencyContractIdsMergesOutboxCrmLocksAndReceivableWriteoffs() {
        OaCrmQueryClient crmClient = mock(OaCrmQueryClient.class);
        OaContractMapper contractMapper = mock(OaContractMapper.class);
        OaInvoiceReceiptMapper invoiceReceiptMapper = mock(OaInvoiceReceiptMapper.class);
        DataScopeHandle dataScopeHandle = mock(DataScopeHandle.class);
        OaCrmSupportService service = new OaCrmSupportService(
                crmClient, contractMapper, invoiceReceiptMapper, dataScopeHandle);

        List<Long> input = List.of(1L, 2L, 3L, 4L);
        when(contractMapper.selectOutboxLockedContractIds(10L, input)).thenReturn(List.of(1L));

        OaRemoteModels.ContractCurrencyLockVO crmLocks = new OaRemoteModels.ContractCurrencyLockVO();
        crmLocks.setLockedContractIds(List.of(2L));
        OaRemoteModels.ContractReceivableLinkVO link3 = new OaRemoteModels.ContractReceivableLinkVO();
        link3.setContractId(3L);
        link3.setReceivableId(300L);
        OaRemoteModels.ContractReceivableLinkVO link4 = new OaRemoteModels.ContractReceivableLinkVO();
        link4.setContractId(4L);
        link4.setReceivableId(400L);
        crmLocks.setReceivables(List.of(link3, link4));

        when(crmClient.getContractCurrencyLocks(any(OaRemoteModels.ContractCurrencyLockReq.class)))
                .thenReturn(R.ok(crmLocks));
        when(contractMapper.selectWriteoffBusinessIds(10L, List.of(300L, 400L))).thenReturn(List.of(300L));

        Set<Long> locked = service.lockedCurrencyContractIds(10L, input);
        assertEquals(Set.of(1L, 2L, 3L), locked);
    }

    @Test
    void pendingWriteoffAmountExcludesAlreadyRecordedCrmDealEvents() {
        OaCrmQueryClient crmClient = mock(OaCrmQueryClient.class);
        OaContractMapper contractMapper = mock(OaContractMapper.class);
        OaInvoiceReceiptMapper invoiceReceiptMapper = mock(OaInvoiceReceiptMapper.class);
        DataScopeHandle dataScopeHandle = mock(DataScopeHandle.class);
        OaCrmSupportService service = new OaCrmSupportService(
                crmClient, contractMapper, invoiceReceiptMapper, dataScopeHandle);

        OaInvoiceReceiptMapper.PendingWriteoffCandidate c1 = new OaInvoiceReceiptMapper.PendingWriteoffCandidate();
        c1.setInvoiceId(101L);
        c1.setWriteoffId(501L);
        c1.setWriteoffAmount(new BigDecimal("120.50"));

        OaInvoiceReceiptMapper.PendingWriteoffCandidate c2 = new OaInvoiceReceiptMapper.PendingWriteoffCandidate();
        c2.setInvoiceId(102L);
        c2.setWriteoffId(502L);
        c2.setWriteoffAmount(new BigDecimal("79.50"));

        when(invoiceReceiptMapper.selectPendingWriteoffCandidates(99L, 10L)).thenReturn(List.of(c1, c2));
        when(crmClient.listExistingDealEventKeys(any(OaRemoteModels.EventKeysReq.class)))
                .thenReturn(R.ok(List.of("OA_INVOICE_RECEIPT:101:501")));

        BigDecimal pending = service.pendingWriteoffAmount(10L, 99L);
        assertEquals(new BigDecimal("79.50"), pending);
    }
}
