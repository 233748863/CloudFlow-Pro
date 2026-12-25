package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysRoleMenu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysRoleMenuMapper extends BaseMapper<SysRoleMenu> {

    List<Long> selectMenuIdsByRoleId(@Param("roleId") Long roleId);

    List<SysRoleMenu> selectByRoleIds(@Param("roleIds") List<Long> roleIds);

    int deleteByRoleId(@Param("roleId") Long roleId);
}
