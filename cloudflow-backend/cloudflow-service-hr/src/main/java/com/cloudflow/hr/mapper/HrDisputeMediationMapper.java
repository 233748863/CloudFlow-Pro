package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrDisputeMediation;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrDisputeMediationMapper extends BaseMapper<HrDisputeMediation> {

    List<HrDisputeMediation> selectByDispute(@Param("tenantId") Long tenantId,
                                             @Param("disputeId") Long disputeId);
}
