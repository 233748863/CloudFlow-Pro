package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysTenant;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.domain.vo.AuthTenantOptionVO;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 统一会话与引导只读查询 Mapper（100% SQL 归位 XML）
 */
@Mapper
public interface AuthSessionMapper {

    List<AuthTenantOptionVO> selectActiveTenants(@Param("now") LocalDateTime now);

    Page<AuthTenantOptionVO> selectSwitchTenantPage(Page<AuthTenantOptionVO> page,
                                                    @Param("now") LocalDateTime now,
                                                    @Param("keyword") String keyword);

    SysTenant selectTenantByCode(@Param("tenantCode") String tenantCode);

    SysTenant selectTenantById(@Param("tenantId") Long tenantId);

    SysUser selectUserById(@Param("userId") Long userId);

    SysUser selectUserByUsernameAndTenant(@Param("username") String username,
                                          @Param("tenantId") Long tenantId);

    SysUser selectUserByIdAndTenant(@Param("userId") Long userId,
                                    @Param("tenantId") Long tenantId);

    long countUserByUsernameAndTenant(@Param("username") String username,
                                      @Param("tenantId") Long tenantId);

    String selectDeptNameById(@Param("deptId") Long deptId,
                              @Param("tenantId") Long tenantId);

    long countActiveOAuthGrants(@Param("tenantId") Long tenantId,
                                @Param("userId") Long userId);
}
