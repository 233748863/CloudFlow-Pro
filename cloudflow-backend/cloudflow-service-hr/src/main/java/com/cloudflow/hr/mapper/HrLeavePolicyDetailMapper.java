package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrLeavePolicyDetail;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrLeavePolicyDetailMapper extends BaseMapper<HrLeavePolicyDetail> {

    List<HrLeavePolicyDetail> selectByPolicyOrderTypeAsc(@Param("tenantId") Long tenantId,
                                                         @Param("policyId") Long policyId);

    long countByPolicyAndType(@Param("tenantId") Long tenantId,
                              @Param("policyId") Long policyId,
                              @Param("leaveTypeId") Long leaveTypeId);
}
