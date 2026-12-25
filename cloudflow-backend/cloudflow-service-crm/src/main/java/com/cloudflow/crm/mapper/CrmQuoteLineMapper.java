package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmQuoteLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmQuoteLineMapper extends BaseMapper<CrmQuoteLine> {
    List<CrmQuoteLine> selectByQuoteId(@Param("tenantId") Long tenantId, @Param("quoteId") Long quoteId);
    int softDeleteByQuoteId(@Param("tenantId") Long tenantId, @Param("quoteId") Long quoteId, @Param("updateBy") String updateBy);
}
