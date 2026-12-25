package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmPriceBookEntry;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmPriceBookEntryMapper extends BaseMapper<CrmPriceBookEntry> {

    List<CrmPriceBookEntry> selectByPriceBookId(@Param("tenantId") Long tenantId,
                                                @Param("priceBookId") Long priceBookId,
                                                @Param("keyword") String keyword,
                                                @Param("status") String status);

    CrmPriceBookEntry selectByBookAndProduct(@Param("tenantId") Long tenantId,
                                             @Param("priceBookId") Long priceBookId,
                                             @Param("productId") Long productId);

    List<CrmPriceBookEntry> selectByBookAndProductIds(@Param("tenantId") Long tenantId,
                                                      @Param("priceBookId") Long priceBookId,
                                                      @Param("productIds") List<Long> productIds);

    int softDeleteByIds(@Param("tenantId") Long tenantId,
                        @Param("ids") List<Long> ids,
                        @Param("updateBy") String updateBy);
}
