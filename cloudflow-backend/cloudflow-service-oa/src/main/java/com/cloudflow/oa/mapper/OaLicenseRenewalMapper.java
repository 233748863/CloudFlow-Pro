package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaLicenseRenewal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;

/**
 * 证照续期申请 Mapper。
 */
@Mapper
public interface OaLicenseRenewalMapper extends BaseMapper<OaLicenseRenewal> {

    Integer getTodayRenewalMaxSeq();

    long countPendingRenewal(@Param("currentId") Long currentId,
                             @Param("licenseId") Long licenseId,
                             @Param("statuses") Collection<String> statuses);
}
