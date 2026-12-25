package com.cloudflow.crm.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.crm.domain.CrmQuote;
import com.cloudflow.crm.domain.CrmQuoteLine;
import com.cloudflow.crm.domain.vo.CrmQuoteVO;

import java.util.List;

public interface ICrmQuoteService extends IService<CrmQuote> {

    PageResult<CrmQuote> queryPage(CrmQuote query, PageQuery pageQuery);

    PageResult<CrmQuoteVO> queryVoPage(CrmQuote query, PageQuery pageQuery);

    CrmQuoteVO getQuoteDetail(Long quoteId);

    CrmQuote getAccessibleQuote(Long quoteId);

    boolean createQuote(CrmQuote quote, List<CrmQuoteLine> lines);

    CrmQuoteVO createQuoteFromOpportunity(Long opportunityId, Long priceBookId);

    boolean updateQuote(CrmQuote quote, List<CrmQuoteLine> lines);

    boolean submitQuote(Long quoteId);

    boolean sendQuote(Long quoteId);

    boolean acceptQuote(Long quoteId);

    boolean expireQuote(Long quoteId);

    Long createContractDraft(Long quoteId);
}
