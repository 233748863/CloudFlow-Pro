package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaSealExpiryReminderLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 印章到期提醒日志 Mapper。
 */
@Mapper
public interface OaSealExpiryReminderLogMapper extends BaseMapper<OaSealExpiryReminderLog> {

    long countExistingReminder(@Param("sealId") Long sealId,
                               @Param("expireDate") LocalDate expireDate,
                               @Param("daysBefore") Integer daysBefore,
                               @Param("recipientId") Long recipientId);

    List<OaSealExpiryReminderLog> selectBySealId(@Param("sealId") Long sealId);
}
