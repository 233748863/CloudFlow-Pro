package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaLicense;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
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
}
