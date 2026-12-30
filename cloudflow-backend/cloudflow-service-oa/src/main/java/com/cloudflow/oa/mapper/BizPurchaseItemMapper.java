package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.BizPurchaseItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 采购明细 Mapper。
 */
@Mapper
public interface BizPurchaseItemMapper extends BaseMapper<BizPurchaseItem> {

    List<BizPurchaseItem> selectByPurchaseId(@Param("purchaseId") Long purchaseId,
                                             @Param("tenantId") Long tenantId);

    int deleteByPurchaseId(@Param("purchaseId") Long purchaseId,
                           @Param("tenantId") Long tenantId);
}
