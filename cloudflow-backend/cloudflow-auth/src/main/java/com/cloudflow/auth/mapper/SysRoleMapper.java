package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysRole;
import com.cloudflow.auth.domain.dto.RoleOptionDTO;
import com.cloudflow.auth.domain.vo.SysRoleVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysRoleMapper extends BaseMapper<SysRole> {

    Page<SysRoleVO> selectRolePage(Page<SysRoleVO> page,
                                   @Param("roleName") String roleName,
                                   @Param("roleKey") String roleKey,
                                   @Param("status") String status);

    List<SysRole> selectRoleListByFilter(@Param("roleName") String roleName,
                                         @Param("roleKey") String roleKey,
                                         @Param("status") String status);

    List<RoleOptionDTO> selectActiveRoleOptions();

    SysRole selectByRoleIdAndTenant(@Param("roleId") Long roleId, @Param("tenantId") Long tenantId);

    SysRole selectOneByRoleKey(@Param("roleKey") String roleKey, @Param("tenantId") Long tenantId);
}
