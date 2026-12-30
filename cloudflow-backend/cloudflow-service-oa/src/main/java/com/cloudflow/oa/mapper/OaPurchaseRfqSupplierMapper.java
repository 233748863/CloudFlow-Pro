package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaPurchaseRfqSupplier;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaPurchaseRfqSupplierMapper extends BaseMapper<OaPurchaseRfqSupplier> {
    OaPurchaseRfqSupplier selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    OaPurchaseRfqSupplier selectByRfqAndSupplier(@Param("tenantId") Long tenantId,
                                                 @Param("rfqId") Long rfqId,
                                                 @Param("supplierId") Long supplierId);

    List<OaPurchaseRfqSupplier> selectByRfqId(@Param("tenantId") Long tenantId,
                                              @Param("rfqId") Long rfqId);
}
