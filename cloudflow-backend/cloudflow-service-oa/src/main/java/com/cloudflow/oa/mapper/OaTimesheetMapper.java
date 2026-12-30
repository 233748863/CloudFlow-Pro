package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaTimesheet;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OaTimesheetMapper extends BaseMapper<OaTimesheet> {

    OaTimesheet selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    Page<OaTimesheet> selectPageByCondition(Page<OaTimesheet> page,
                                            @Param("tenantId") Long tenantId,
                                            @Param("status") String status,
                                            @Param("employeeId") Long employeeId,
                                            @Param("reviewIds") List<Long> reviewIds,
                                            @Param("reviewMode") boolean reviewMode);

    int softDeleteByVersion(@Param("timesheetId") Long timesheetId,
                            @Param("tenantId") Long tenantId,
                            @Param("version") Integer version,
                            @Param("nextVersion") Integer nextVersion,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);
}
