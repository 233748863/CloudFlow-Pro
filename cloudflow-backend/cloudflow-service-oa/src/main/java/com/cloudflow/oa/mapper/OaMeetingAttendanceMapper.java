package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaMeetingAttendance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaMeetingAttendanceMapper extends BaseMapper<OaMeetingAttendance> {
    List<OaMeetingAttendance> selectByMinutesId(@Param("tenantId") Long tenantId, @Param("minutesId") Long minutesId);

    Long countActiveByMinutesId(@Param("tenantId") Long tenantId, @Param("minutesId") Long minutesId);
}
