package com.cloudflow.oa.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.oa.domain.OaInvoice;
import com.cloudflow.oa.domain.OaInvoiceWriteoff;
import com.cloudflow.oa.domain.vo.InvoiceVO;

import java.util.List;

public interface IOaInvoiceService extends IService<OaInvoice> {

    PageResult<InvoiceVO> queryPage(OaInvoice query, PageQuery pageQuery);

    PageResult<InvoiceVO> queryPage(OaInvoice query, String keyword, PageQuery pageQuery);

    InvoiceVO getInvoiceInfo(Long invoiceId);

    boolean removeInvoices(List<Long> ids);

    boolean createInvoice(OaInvoice invoice);

    boolean updateInvoice(OaInvoice invoice);

    boolean bindInvoice(Long invoiceId, OaInvoice invoice);

    boolean writeoffInvoice(OaInvoiceWriteoff writeoff);

    boolean writeoffInvoice(OaInvoiceWriteoff writeoff, Integer invoiceVersion);

    boolean voidInvoice(Long invoiceId, String remark);

    InvoiceVO verifyInvoice(Long invoiceId, String verifyCode);

    List<OaInvoiceWriteoff> listWriteoffHistory(Long invoiceId);
}
