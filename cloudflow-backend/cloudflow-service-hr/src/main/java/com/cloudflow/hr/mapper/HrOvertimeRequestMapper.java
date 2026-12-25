package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.dto.HrHRequests.OvertimeQuery;
import com.cloudflow.hr.domain.entity.HrOvertimeRequest;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrOvertimeRequestMapper extends BaseMapper<HrOvertimeRequest> {

    Page<HrOvertimeRequest> selectScopedPage(Page<HrOvertimeRequest> page,
                                             @Param("tenantId") Long tenantId,
                                             @Param("employeeIds") List<Long> employeeIds,
                                             @Param("query") OvertimeQuery query);
}
