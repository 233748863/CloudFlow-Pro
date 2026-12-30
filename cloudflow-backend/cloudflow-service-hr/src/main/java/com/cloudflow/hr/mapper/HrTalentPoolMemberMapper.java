package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrTalentPoolMember;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HrTalentPoolMemberMapper extends BaseMapper<HrTalentPoolMember> {

    List<HrTalentPoolMember> selectByPoolAndStatus(@Param("tenantId") Long tenantId,
                                                   @Param("poolId") Long poolId,
                                                   @Param("status") String status);

    HrTalentPoolMember selectByPoolAndEmployee(@Param("tenantId") Long tenantId,
                                               @Param("poolId") Long poolId,
                                               @Param("employeeId") Long employeeId);

    int rejoinPool(@Param("tenantId") Long tenantId,
                   @Param("id") Long id,
                   @Param("joinedAt") LocalDateTime joinedAt,
                   @Param("joinedReviewId") Long joinedReviewId,
                   @Param("updateBy") String updateBy,
                   @Param("updateTime") LocalDateTime updateTime);
}
