package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaInvoice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaInvoiceMapper extends BaseMapper<OaInvoice> {
    OaInvoice lockById(@Param("id") Long id, @Param("tenantId") Long tenantId);
    int removeLocked(@Param("record") OaInvoice record);

    Page<OaInvoice> selectInvoicePage(Page<OaInvoice> page,
                                      @Param("invoiceDirection") String invoiceDirection,
                                      @Param("keyword") String keyword,
                                      @Param("invoiceCode") String invoiceCode,
                                      @Param("invoiceNo") String invoiceNo,
                                      @Param("status") String status,
                                      @Param("receivableId") Long receivableId,
                                      @Param("customerId") Long customerId);

    List<OaInvoice> selectByExpenseClaimId(@Param("expenseClaimId") Long expenseClaimId);

    List<OaInvoice> selectByPaymentRequestId(@Param("paymentRequestId") Long paymentRequestId);

    List<OaInvoice> selectByContractId(@Param("contractId") Long contractId);

    List<OaInvoice> selectByPurchaseId(@Param("purchaseId") Long purchaseId);

    long countActiveByCodeAndNo(@Param("tenantId") Long tenantId,
                                @Param("invoiceCode") String invoiceCode,
                                @Param("invoiceNo") String invoiceNo,
                                @Param("excludeId") Long excludeId);
}
