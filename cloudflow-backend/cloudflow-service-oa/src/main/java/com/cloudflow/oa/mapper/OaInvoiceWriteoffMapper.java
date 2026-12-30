package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaInvoiceWriteoff;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaInvoiceWriteoffMapper extends BaseMapper<OaInvoiceWriteoff> {

    List<OaInvoiceWriteoff> selectByInvoiceIdOrdered(@Param("invoiceId") Long invoiceId);

    List<OaInvoiceWriteoff> selectByInvoiceId(@Param("invoiceId") Long invoiceId);
}
