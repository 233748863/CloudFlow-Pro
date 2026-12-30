package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysRoleMutex;
import com.cloudflow.auth.domain.vo.SysRoleMutexVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysRoleMutexMapper extends BaseMapper<SysRoleMutex> {

    List<SysRoleMutexVO> selectMutexRuleList(@Param("tenantId") Long tenantId);

    List<SysRoleMutex> selectAllOrdered(@Param("tenantId") Long tenantId);

    long countByPair(@Param("tenantId") Long tenantId,
                     @Param("roleId1") Long roleId1,
                     @Param("roleId2") Long roleId2);

    int deleteByIdAndTenant(@Param("id") Long id, @Param("tenantId") Long tenantId);

    int deleteByRoleIds(@Param("roleIds") List<Long> roleIds, @Param("tenantId") Long tenantId);
}
