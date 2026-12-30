package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaSupplierQuotation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaSupplierQuotationMapper extends BaseMapper<OaSupplierQuotation> {
    OaSupplierQuotation selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    List<OaSupplierQuotation> selectByRfqAndEntry(@Param("tenantId") Long tenantId,
                                                  @Param("rfqId") Long rfqId,
                                                  @Param("entryBy") Long entryBy);

    List<OaSupplierQuotation> selectByRfqAndStatus(@Param("tenantId") Long tenantId,
                                                   @Param("rfqId") Long rfqId,
                                                   @Param("status") String status);

    long countActiveByRfqAndSupplier(@Param("tenantId") Long tenantId,
                                     @Param("rfqId") Long rfqId,
                                     @Param("supplierId") Long supplierId);

    long countActiveByRfqAndStatus(@Param("tenantId") Long tenantId,
                                   @Param("rfqId") Long rfqId,
                                   @Param("status") String status);
}
