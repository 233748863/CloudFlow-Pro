package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaLicenseExpiryReminderLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 证照到期提醒日志 Mapper。
 */
@Mapper
public interface OaLicenseExpiryReminderLogMapper extends BaseMapper<OaLicenseExpiryReminderLog> {

    long countExistingReminder(@Param("licenseId") Long licenseId,
                               @Param("expireDate") LocalDate expireDate,
                               @Param("daysBefore") Integer daysBefore,
                               @Param("recipientId") Long recipientId);

    List<OaLicenseExpiryReminderLog> selectByLicenseId(@Param("licenseId") Long licenseId);
}
