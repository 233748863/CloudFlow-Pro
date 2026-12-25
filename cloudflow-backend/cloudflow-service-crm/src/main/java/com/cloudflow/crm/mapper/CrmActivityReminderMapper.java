package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmActivityReminder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmActivityReminderMapper extends BaseMapper<CrmActivityReminder> {
    List<CrmActivityReminder> selectByActivityId(@Param("tenantId") Long tenantId, @Param("activityId") Long activityId);
    List<CrmActivityReminder> selectPendingByTenant(@Param("tenantId") Long tenantId);
}
