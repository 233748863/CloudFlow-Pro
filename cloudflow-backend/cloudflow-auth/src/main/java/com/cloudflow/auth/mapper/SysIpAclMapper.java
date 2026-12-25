package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysIpAcl;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysIpAclMapper extends BaseMapper<SysIpAcl> {

    Page<SysIpAcl> selectAclPage(Page<SysIpAcl> page,
                                 @Param("keyword") String keyword,
                                 @Param("mode") String mode,
                                 @Param("status") String status);

    List<SysIpAcl> selectActiveList(@Param("now") LocalDateTime now);

    @InterceptorIgnore(tenantLine = "true")
    List<SysIpAcl> selectAllActiveAcrossTenants(@Param("now") LocalDateTime now);
}
