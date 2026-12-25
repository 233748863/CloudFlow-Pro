package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrGrievanceRecord;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrGrievanceRecordMapper extends BaseMapper<HrGrievanceRecord> {

    List<HrGrievanceRecord> selectByGrievance(@Param("tenantId") Long tenantId,
                                              @Param("grievanceId") Long grievanceId,
                                              @Param("mine") boolean mine);

    long countReminderRecord(@Param("tenantId") Long tenantId,
                             @Param("grievanceId") Long grievanceId,
                             @Param("content") String content);
}
