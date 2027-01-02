package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrContractSignature;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface HrContractSignatureMapper extends BaseMapper<HrContractSignature> {

    List<HrContractSignature> selectBySigner(@Param("tenantId") Long tenantId,
                                             @Param("signerId") Long signerId);

    List<HrContractSignature> selectByContractIds(@Param("tenantId") Long tenantId,
                                                  @Param("contractIds") Collection<Long> contractIds);

    int markCancelled(@Param("tenantId") Long tenantId,
                      @Param("id") Long id,
                      @Param("updateBy") String updateBy,
                      @Param("updateTime") LocalDateTime updateTime);

    int markSigned(@Param("tenantId") Long tenantId,
                   @Param("id") Long id,
                   @Param("signTime") LocalDateTime signTime,
                   @Param("updateTime") LocalDateTime updateTime);

    int markEsigned(@Param("tenantId") Long tenantId,
                    @Param("id") Long id,
                    @Param("esignTransactionId") String esignTransactionId,
                    @Param("esignDocHash") String esignDocHash,
                    @Param("ipAddress") String ipAddress,
                    @Param("signTime") LocalDateTime signTime,
                    @Param("updateTime") LocalDateTime updateTime);

    int bindProcessInstanceIfEmpty(@Param("tenantId") Long tenantId,
                                   @Param("id") Long id,
                                   @Param("processInstanceId") String processInstanceId,
                                   @Param("updateTime") LocalDateTime updateTime);
}
