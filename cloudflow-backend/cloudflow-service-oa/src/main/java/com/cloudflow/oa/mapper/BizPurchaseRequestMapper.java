package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.oa.domain.BizPurchaseRequest;
import com.cloudflow.oa.domain.vo.PurchaseRequestVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 采购申请 Mapper。
 */
@Mapper
public interface BizPurchaseRequestMapper extends BaseMapper<BizPurchaseRequest> {

    IPage<BizPurchaseRequest> selectPageByDataScope(Page<BizPurchaseRequest> page,
                                                    @Param("status") String status,
                                                    @Param("supplierId") Long supplierId,
                                                    @Param("userId") Long userId,
                                                    @Param("dataScope") DataScope dataScope);

    List<BizPurchaseRequest> selectListByDataScope(@Param("status") String status,
                                                   @Param("supplierId") Long supplierId,
                                                   @Param("userId") Long userId,
                                                   @Param("dataScope") DataScope dataScope);

    /**
     * 查询采购申请详情（含明细）。
     */
    PurchaseRequestVO selectRequestWithItems(@Param("id") Long id);

    PurchaseRequestVO selectWithItemsByPaymentRequestId(@Param("paymentRequestId") Long paymentRequestId);

    PurchaseRequestVO selectPrintableWithItems(@Param("id") Long id, @Param("tenantId") Long tenantId,
                                               @Param("dataScope") DataScope dataScope);

    /**
     * 获取今日采购单号最大序号。
     */
    Integer getTodayMaxSeq();

    BizPurchaseRequest selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    int updatePaymentStatusByPaymentRequestId(@Param("paymentRequestId") Long paymentRequestId,
                                              @Param("paymentStatus") String paymentStatus,
                                              @Param("updateBy") String updateBy,
                                              @Param("updateTime") LocalDateTime updateTime);

    int updateThreeWayMatchStatus(@Param("id") Long id,
                                  @Param("threeWayMatchStatus") String threeWayMatchStatus,
                                  @Param("updateBy") String updateBy,
                                  @Param("updateTime") LocalDateTime updateTime);

    int bindInstance(@Param("id") Long id,
                     @Param("reservation") String reservation,
                     @Param("instanceId") String instanceId,
                     @Param("updateTime") LocalDateTime updateTime);

    int updateStatusByInstance(@Param("id") Long id,
                               @Param("instanceId") String instanceId,
                               @Param("status") String status,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);

    BizPurchaseRequest selectActiveById(@Param("tenantId") Long tenantId, @Param("id") Long id);

    int cancelForOffboard(@Param("tenantId") Long tenantId,
                          @Param("id") Long id,
                          @Param("cancellableStatuses") Collection<String> cancellableStatuses,
                          @Param("targetStatus") String targetStatus,
                          @Param("paymentStatus") String paymentStatus,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);

    long countBlockingByUserId(@Param("userId") Long userId,
                               @Param("statuses") Collection<String> statuses);
}
