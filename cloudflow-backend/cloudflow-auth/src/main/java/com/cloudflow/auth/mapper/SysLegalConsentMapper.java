package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysLegalConsent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SysLegalConsentMapper extends BaseMapper<SysLegalConsent> {

    long countByTenantUserRelease(@Param("tenantId") Long tenantId,
                                  @Param("userId") Long userId,
                                  @Param("releaseCode") String releaseCode);
}
