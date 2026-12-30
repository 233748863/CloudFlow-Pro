package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaLicense;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 证照台账 Mapper。
 */
@Mapper
public interface OaLicenseMapper extends BaseMapper<OaLicense> {

    Integer getTodayBorrowMaxSeq();

    List<OaLicense> selectExpiringLicenses(@Param("excludedStatus") String excludedStatus,
                                           @Param("startDate") LocalDate startDate,
                                           @Param("endDate") LocalDate endDate,
                                           @Param("limit") int limit);

    long countExpiringLicenses(@Param("excludedStatus") String excludedStatus,
                               @Param("startDate") LocalDate startDate,
                               @Param("endDate") LocalDate endDate);

    Page<OaLicense> selectLicensePage(Page<OaLicense> page,
                                      @Param("licenseName") String licenseName,
                                      @Param("licenseCode") String licenseCode,
                                      @Param("licenseNo") String licenseNo,
                                      @Param("licenseType") String licenseType,
                                      @Param("status") String status);

    List<OaLicense> selectAvailableList(@Param("status") String status);

    Page<OaLicense> selectExpiringPage(Page<OaLicense> page,
                                       @Param("excludedStatus") String excludedStatus,
                                       @Param("startDate") LocalDate startDate,
                                       @Param("endDate") LocalDate endDate);

    List<OaLicense> selectByExpireDateExcludingStatus(@Param("excludedStatus") String excludedStatus,
                                                      @Param("expireDate") LocalDate expireDate);

    int softDeleteByVersion(@Param("licenseId") Long licenseId,
                            @Param("tenantId") Long tenantId,
                            @Param("version") Integer version,
                            @Param("nextVersion") Integer nextVersion,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);
}
