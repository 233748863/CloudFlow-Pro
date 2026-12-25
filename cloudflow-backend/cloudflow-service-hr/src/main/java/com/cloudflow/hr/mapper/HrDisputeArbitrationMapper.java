package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrDisputeArbitration;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrDisputeArbitrationMapper extends BaseMapper<HrDisputeArbitration> {

    List<HrDisputeArbitration> selectByDispute(@Param("tenantId") Long tenantId,
                                               @Param("disputeId") Long disputeId);
}
