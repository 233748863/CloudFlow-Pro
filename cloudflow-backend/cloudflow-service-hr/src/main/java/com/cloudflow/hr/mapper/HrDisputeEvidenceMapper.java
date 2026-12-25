package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrDisputeEvidence;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrDisputeEvidenceMapper extends BaseMapper<HrDisputeEvidence> {

    List<HrDisputeEvidence> selectByDispute(@Param("tenantId") Long tenantId,
                                            @Param("disputeId") Long disputeId);

    HrDisputeEvidence selectByDisputeAndFile(@Param("tenantId") Long tenantId,
                                             @Param("disputeId") Long disputeId,
                                             @Param("fileId") Long fileId);
}
