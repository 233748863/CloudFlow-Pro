package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaBorrowReminderLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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
}
