package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.MeetingRoom;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MeetingRoomMapper extends BaseMapper<MeetingRoom> {

    int updateBaseFieldsWithVersion(@Param("room") MeetingRoom room, @Param("tenantId") Long tenantId);
}
