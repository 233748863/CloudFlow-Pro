package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaBorrowReminderLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 借用逾期催还 Mapper。
 */
@Mapper
public interface OaBorrowReminderLogMapper extends BaseMapper<OaBorrowReminderLog> {

    OaBorrowReminderLog selectLatestByBizAndResource(@Param("tenantId") Long tenantId,
                                                     @Param("businessType") String businessType,
                                                     @Param("businessId") Long businessId,
                                                     @Param("resourceId") Long resourceId,
                                                     @Param("applicantId") Long applicantId);

    long countByBizAndReminderType(@Param("businessType") String businessType,
                                   @Param("businessId") Long businessId,
                                   @Param("reminderType") String reminderType);

    List<OaBorrowReminderLog> selectByBizOrderByTimeDesc(@Param("businessType") String businessType,
                                                         @Param("businessId") Long businessId);
}
