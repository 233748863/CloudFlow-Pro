package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrLeavePolicy;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrLeavePolicyMapper extends BaseMapper<HrLeavePolicy> {

    List<HrLeavePolicy> selectPolicyList(@Param("tenantId") Long tenantId,
                                         @Param("status") String status);
}
