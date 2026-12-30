package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmApproval;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface CrmApprovalMapper extends BaseMapper<CrmApproval> {
    CrmApproval lockById(@Param("id") Long id);

    int updateStatusByInstanceId(@Param("approvalId") Long approvalId,
                                 @Param("instanceId") String instanceId,
                                 @Param("status") String status,
                                 @Param("approvalComment") String approvalComment,
                                 @Param("updateBy") String updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);

    int bindInstanceIdIfPending(@Param("approvalId") Long approvalId,
                                @Param("instanceId") String instanceId,
                                @Param("updateBy") String updateBy,
                                @Param("updateTime") LocalDateTime updateTime);

    long countPendingByBusinessRef(@Param("tenantId") Long tenantId,
                                   @Param("businessType") String businessType,
                                   @Param("businessRefType") String businessRefType,
                                   @Param("businessRefId") Long businessRefId);

    List<CrmApproval> selectPendingByBusinessTypeAndRefId(@Param("tenantId") Long tenantId,
                                                          @Param("businessType") String businessType,
                                                          @Param("businessRefId") Long businessRefId);

    long countByBusinessRef(@Param("tenantId") Long tenantId,
                            @Param("businessRefType") String businessRefType,
                            @Param("businessRefId") Long businessRefId);
}
