package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaTimesheetDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OaTimesheetDetailMapper extends BaseMapper<OaTimesheetDetail> {

    OaTimesheetDetail selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    long countActiveByTaskId(@Param("taskId") Long taskId);

    List<OaTimesheetDetail> selectActiveByTimesheetId(@Param("tenantId") Long tenantId,
                                                      @Param("timesheetId") Long timesheetId);

    int softDeleteByTimesheetId(@Param("tenantId") Long tenantId,
                                @Param("timesheetId") Long timesheetId);

    int softDeleteByTimesheetIdWithAudit(@Param("tenantId") Long tenantId,
                                         @Param("timesheetId") Long timesheetId,
                                         @Param("updateBy") String updateBy,
                                         @Param("updateTime") LocalDateTime updateTime);
}
