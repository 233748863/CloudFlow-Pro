package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysUserTotp;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysUserTotpMapper extends BaseMapper<SysUserTotp> {

    List<SysUserTotp> selectByTenantAndUser(@Param("tenantId") Long tenantId, @Param("userId") Long userId);

    SysUserTotp selectOneByUserAndTenant(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    int resetPendingSetup(@Param("id") Long id,
                          @Param("secretCiphertext") String secretCiphertext,
                          @Param("updateTime") LocalDateTime updateTime);

    int consumeStep(@Param("id") Long id,
                    @Param("step") long step,
                    @Param("updateTime") LocalDateTime updateTime);
}
