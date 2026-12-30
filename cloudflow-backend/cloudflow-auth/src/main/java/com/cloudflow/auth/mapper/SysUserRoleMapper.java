package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysUserRole;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SysUserRoleMapper extends BaseMapper<SysUserRole> {

    List<Long> selectUserIdsByRoleId(@Param("roleId") Long roleId);

    List<SysUserRole> selectByRoleIdsAndTenant(
            @Param("tenantId") Long tenantId,
            @Param("roleIds") Collection<Long> roleIds);

    List<SysUserRole> selectByUserId(@Param("userId") Long userId);

    List<SysUserRole> selectByUserIds(@Param("userIds") Collection<Long> userIds);

    int deleteByUserId(@Param("userId") Long userId);
}
