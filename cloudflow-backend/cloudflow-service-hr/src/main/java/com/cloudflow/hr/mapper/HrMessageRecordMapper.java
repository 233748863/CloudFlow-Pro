package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrMessageRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 统一消息记录查询 Mapper。 */
@Mapper
public interface HrMessageRecordMapper extends BaseMapper<HrMessageRecord> {

    List<HrMessageRecord> selectUnreadInternal(@Param("tenantId") Long tenantId,
                                               @Param("receiverId") Long receiverId,
                                               @Param("limit") int limit);

    long countUnreadInternal(@Param("tenantId") Long tenantId,
                             @Param("receiverId") Long receiverId);
}
