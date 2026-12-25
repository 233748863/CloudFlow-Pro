package com.cloudflow.crm.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.crm.domain.CrmReceivable;
import com.cloudflow.crm.domain.dto.CrmReceivableWriteoffDTO;
import com.cloudflow.crm.domain.dto.ReceivableInvoiceSyncDTO;
import com.cloudflow.crm.domain.vo.CrmReceivableAgingBucketVO;
import com.cloudflow.crm.domain.vo.CrmReceivableVO;

import java.util.List;

public interface ICrmReceivableService extends IService<CrmReceivable> {

    PageResult<CrmReceivable> queryPage(CrmReceivable query, PageQuery pageQuery);

    PageResult<CrmReceivableVO> queryVoPage(CrmReceivable query, PageQuery pageQuery);

    CrmReceivable getAccessibleReceivable(Long receivableId);

    CrmReceivableVO getReceivableDetail(Long receivableId);

    boolean createReceivable(CrmReceivable receivable);

    boolean updateReceivable(CrmReceivable receivable);

    boolean confirmReceipt(Long receivableId, Integer version);

    boolean writeoffReceivable(Long receivableId, CrmReceivableWriteoffDTO writeoffDTO);

    boolean bindInvoice(Long receivableId, Long invoiceId);

    boolean syncInvoiceStatus(Long receivableId, ReceivableInvoiceSyncDTO syncDTO);

    boolean removeReceivables(List<Long> ids);

    List<CrmReceivableAgingBucketVO> getAgingBuckets();
}
