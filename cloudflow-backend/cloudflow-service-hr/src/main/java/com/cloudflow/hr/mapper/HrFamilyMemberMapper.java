package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrFamilyMember;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HrFamilyMemberMapper extends BaseMapper<HrFamilyMember> {

    List<HrFamilyMember> selectByEmployee(@Param("tenantId") Long tenantId,
                                          @Param("employeeId") Long employeeId);

    int softDeleteById(@Param("tenantId") Long tenantId,
                       @Param("id") Long id,
                       @Param("updateBy") String updateBy,
                       @Param("updateTime") LocalDateTime updateTime);
}
