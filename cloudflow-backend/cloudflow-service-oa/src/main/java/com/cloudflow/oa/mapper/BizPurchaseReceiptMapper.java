package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.BizPurchaseReceipt;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 采购入库记录 Mapper。
 */
@Mapper
public interface BizPurchaseReceiptMapper extends BaseMapper<BizPurchaseReceipt> {

    BizPurchaseReceipt selectByTenantAndId(@Param("tenantId") Long tenantId, @Param("id") Long id);

    long countByPurchaseId(@Param("tenantId") Long tenantId, @Param("purchaseId") Long purchaseId);
}
