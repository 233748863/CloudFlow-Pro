package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfCopyRecord;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfCopyRecordMapper extends BaseMapper<WfCopyRecord> {
    int insertIgnore(@Param("record") WfCopyRecord record);
    int markReadByIds(@Param("tenantId") Long tenantId,
                      @Param("userId") Long userId,
                      @Param("copyIds") List<Long> copyIds,
                      @Param("readTime") LocalDateTime readTime);
    int markAllRead(@Param("tenantId") Long tenantId,
                    @Param("userId") Long userId,
                    @Param("readTime") LocalDateTime readTime);
    long countByInstanceAndUser(@Param("tenantId") Long tenantId,
                                @Param("instanceId") String instanceId,
                                @Param("userId") Long userId);
}
