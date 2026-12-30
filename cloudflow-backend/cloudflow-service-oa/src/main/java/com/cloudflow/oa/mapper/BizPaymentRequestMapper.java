package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.oa.domain.BizPaymentRequest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 付款申请Mapper接口
 */
@Mapper
public interface BizPaymentRequestMapper extends BaseMapper<BizPaymentRequest> {

    BizPaymentRequest selectByIdWithDataScope(@Param("id") Long id,
                                              @Param("tenantId") Long tenantId,
                                              @Param("dataScope") DataScope dataScope);

    BizPaymentRequest selectForUpdate(@Param("id") Long id,
                                      @Param("tenantId") Long tenantId);

    IPage<BizPaymentRequest> selectPageByDataScope(Page<BizPaymentRequest> page,
                                                   @Param("status") String status,
                                                   @Param("paymentType") String paymentType,
                                                   @Param("userId") Long userId,
                                                   @Param("dataScope") DataScope dataScope);

    List<BizPaymentRequest> selectListByDataScope(@Param("status") String status,
                                                  @Param("paymentType") String paymentType,
                                                  @Param("userId") Long userId,
                                                  @Param("dataScope") DataScope dataScope);

    /**
     * 获取今日付款单号最大序号
     */
    Integer getTodayMaxSeq();

    /**
     * 按部门统计月度付款费用
     */
    List<Map<String, Object>> selectMonthlyPaymentByDept(@Param("month") String month);

    int softDeleteByTenantAndStatus(@Param("id") Long id,
                                    @Param("tenantId") Long tenantId,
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

    int updateInvoiceStatus(@Param("id") Long id,
                            @Param("invoiceStatus") String invoiceStatus,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);

    int updateOrdinaryPayment(@Param("payment") BizPaymentRequest payment);

    int cancelForOffboard(@Param("tenantId") Long tenantId,
                          @Param("id") Long id,
                          @Param("cancellableStatuses") Collection<String> cancellableStatuses,
                          @Param("targetStatus") String targetStatus,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);

    long countBlockingByUserId(@Param("userId") Long userId,
                               @Param("statuses") Collection<String> statuses);
}
