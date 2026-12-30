package com.cloudflow.oa.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.oa.domain.BizPaymentRequest;
import com.cloudflow.oa.domain.BizPurchaseItem;
import com.cloudflow.oa.domain.BizPurchaseRequest;
import com.cloudflow.oa.domain.dto.PurchaseFromSuggestionDTO;
import com.cloudflow.oa.domain.dto.PurchaseReceiptDTO;
import com.cloudflow.oa.domain.vo.ConsumableResults;
import com.cloudflow.oa.domain.vo.PurchaseRequestVO;

import java.util.List;

/**
 * 行政采购申请 Service。
 */
public interface IPurchaseRequestService extends IService<BizPurchaseRequest> {

    Page<BizPurchaseRequest> queryPage(Integer pageNum, Integer pageSize, String status, Long supplierId, Long userId);

    PurchaseRequestVO getRequestWithItems(Long id);

    PurchaseRequestVO getAccessibleRequestWithItems(Long id);

    String generatePurchaseNo();

    boolean createPurchase(BizPurchaseRequest purchase, List<BizPurchaseItem> items);

    boolean updatePurchase(BizPurchaseRequest purchase, List<BizPurchaseItem> items);

    boolean submitPurchase(Long id);

    ConsumableResults.StockPosting receivePurchase(Long id, PurchaseReceiptDTO receipt);

    BizPaymentRequest createPaymentRequest(Long id);

    PurchaseRequestVO createFromSuggestion(PurchaseFromSuggestionDTO dto);

    void updatePaymentStatus(Long paymentRequestId, String paymentStatus);

    void releaseBudgetOnRejected(Long purchaseId);

    void deleteDraft(Long id);
}
