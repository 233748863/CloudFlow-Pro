package com.cloudflow.crm.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CrmContractPerformanceMapper {
    Long countReceivablesByContract(@Param("tenantId") Long tenantId, @Param("contractId") Long contractId);
}
