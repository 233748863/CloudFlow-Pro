package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaLicenseRenewal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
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

    int bindInstance(@Param("id") Long id,
                     @Param("reservation") String reservation,
                     @Param("instanceId") String instanceId,
                     @Param("updateBy") String updateBy,
                     @Param("updateTime") LocalDateTime updateTime);

    Page<OaLicenseRenewal> selectRenewalPage(Page<OaLicenseRenewal> page,
                                             @Param("licenseId") Long licenseId,
                                             @Param("applicantId") Long applicantId,
                                             @Param("status") String status,
                                             @Param("renewalNo") String renewalNo,
                                             @Param("licenseName") String licenseName);

    int approveByInstanceAndStatuses(@Param("id") Long id,
                                     @Param("instanceId") String instanceId,
                                     @Param("approvingStatuses") Collection<String> approvingStatuses,
                                     @Param("targetStatus") String targetStatus,
                                     @Param("updateBy") String updateBy,
                                     @Param("updateTime") LocalDateTime updateTime);

    int rejectByInstance(@Param("id") Long id,
                         @Param("instanceId") String instanceId,
                         @Param("targetStatus") String targetStatus,
                         @Param("updateBy") String updateBy,
                         @Param("updateTime") LocalDateTime updateTime);
}
