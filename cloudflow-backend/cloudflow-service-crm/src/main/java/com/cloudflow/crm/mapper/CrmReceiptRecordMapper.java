package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmReceiptRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface CrmReceiptRecordMapper extends BaseMapper<CrmReceiptRecord> {

    List<CrmReceiptRecord> selectByReceivableId(@Param("tenantId") Long tenantId,
                                                @Param("receivableId") Long receivableId);

    BigDecimal sumConfirmedAmount(@Param("tenantId") Long tenantId,
                                  @Param("receivableId") Long receivableId);
}
