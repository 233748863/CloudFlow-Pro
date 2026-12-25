package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrTalentPoolMember;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrTalentPoolMemberMapper extends BaseMapper<HrTalentPoolMember> {

    List<HrTalentPoolMember> selectByPoolAndStatus(@Param("tenantId") Long tenantId,
                                                   @Param("poolId") Long poolId,
                                                   @Param("status") String status);

    HrTalentPoolMember selectByPoolAndEmployee(@Param("tenantId") Long tenantId,
                                               @Param("poolId") Long poolId,
                                               @Param("employeeId") Long employeeId);
}
