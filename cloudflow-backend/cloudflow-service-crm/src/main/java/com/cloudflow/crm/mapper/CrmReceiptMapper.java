package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.crm.domain.vo.CrmRefundReceiptVO;
import java.math.BigDecimal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CrmReceiptMapper {
    Page<CrmRefundReceiptVO> refundSources(Page<CrmRefundReceiptVO> page, @Param("id") Long id, @Param("tenantId") Long tenantId,
            @Param("receiptEventId") Long receiptEventId);
    BigDecimal netReceived(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("currency") String currency);
    Long pendingRefund(@Param("id") Long id, @Param("tenantId") Long tenantId);
}
