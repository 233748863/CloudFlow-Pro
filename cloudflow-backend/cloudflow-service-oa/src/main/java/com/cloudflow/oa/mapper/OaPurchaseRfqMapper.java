package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaPurchaseRfq;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface OaPurchaseRfqMapper extends BaseMapper<OaPurchaseRfq> {
    OaPurchaseRfq selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    IPage<OaPurchaseRfq> selectRfqPage(Page<OaPurchaseRfq> page,
                                       @Param("tenantId") Long tenantId,
                                       @Param("title") String title,
                                       @Param("status") String status);

    List<OaPurchaseRfq> selectActiveByPurchaseRequestId(@Param("tenantId") Long tenantId,
                                                        @Param("purchaseRequestId") Long purchaseRequestId);

    List<OaPurchaseRfq> selectDueForDeadlineScan(@Param("tenantId") Long tenantId,
                                                 @Param("deadline") LocalDate deadline);

    long countRfqEmailResultTrace(@Param("tenantId") Long tenantId,
                                  @Param("rfqId") Long rfqId,
                                  @Param("fingerprint") String fingerprint);
}
