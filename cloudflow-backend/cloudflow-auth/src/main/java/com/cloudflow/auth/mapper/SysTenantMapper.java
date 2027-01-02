package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysTenant;
import com.cloudflow.auth.domain.vo.SysTenantVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 租户 Mapper 接口。
 */
@Mapper
public interface SysTenantMapper extends BaseMapper<SysTenant> {

    Page<SysTenantVO> selectTenantPage(
            Page<SysTenantVO> page,
            @Param("tenantCode") String tenantCode,
            @Param("tenantName") String tenantName,
            @Param("contactName") String contactName,
            @Param("status") String status,
            @Param("excludeTenantId") Long excludeTenantId);

    SysTenantVO selectTenantDetailVO(@Param("tenantId") Long tenantId);

    List<Map<String, Object>> countActiveUsersByTenantIds(@Param("tenantIds") List<Long> tenantIds);

    List<Long> selectActiveTenantIds();

    List<Long> selectAllExistingTenantIds();

    SysTenant selectByTenantCode(@Param("tenantCode") String tenantCode);

    SysTenant selectActiveByTenantCode(@Param("tenantCode") String tenantCode);
}
