package com.cloudflow.oa.mapper;

import com.cloudflow.oa.domain.vo.inner.InnerCrmBudgetVO;
import com.cloudflow.oa.domain.vo.inner.InnerCrmContractVO;
import com.cloudflow.oa.domain.vo.inner.InnerCrmInvoiceVO;
import com.cloudflow.oa.domain.vo.inner.InnerCrmProjectVO;
import com.cloudflow.oa.domain.vo.inner.InnerCrmWriteoffVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

/**
 * OA 供 CRM 内部接口只读查询 Mapper（100% SQL 位于 XML）。
 */
@Mapper
public interface InnerCrmOaMapper {

    InnerCrmContractVO selectContractById(@Param("tenantId") Long tenantId,
                                          @Param("contractId") Long contractId);

    List<InnerCrmContractVO> selectContractsByIds(@Param("tenantId") Long tenantId,
                                                  @Param("contractIds") List<Long> contractIds);

    List<InnerCrmContractVO> selectContractsBySource(@Param("tenantId") Long tenantId,
                                                     @Param("sourceType") String sourceType,
                                                     @Param("sourceId") Long sourceId);

    List<InnerCrmContractVO> selectContractsByCustomer(@Param("tenantId") Long tenantId,
                                                       @Param("customerId") Long customerId);

    InnerCrmInvoiceVO selectInvoiceById(@Param("tenantId") Long tenantId,
                                        @Param("invoiceId") Long invoiceId);

    List<InnerCrmInvoiceVO> selectInvoicesByReceivable(@Param("tenantId") Long tenantId,
                                                       @Param("receivableId") Long receivableId);

    List<InnerCrmInvoiceVO> selectInvoicesByCustomer(@Param("tenantId") Long tenantId,
                                                     @Param("customerId") Long customerId);

    InnerCrmWriteoffVO selectWriteoffById(@Param("tenantId") Long tenantId,
                                          @Param("writeoffId") Long writeoffId);

    BigDecimal selectPendingAmountByReceivable(@Param("tenantId") Long tenantId,
                                               @Param("receivableId") Long receivableId);

    List<InnerCrmProjectVO> selectProjectsByCustomer(@Param("tenantId") Long tenantId,
                                                     @Param("customerId") Long customerId);

    List<InnerCrmBudgetVO> selectBudgetsByProjectIds(@Param("tenantId") Long tenantId,
                                                     @Param("projectIds") List<Long> projectIds);
}
