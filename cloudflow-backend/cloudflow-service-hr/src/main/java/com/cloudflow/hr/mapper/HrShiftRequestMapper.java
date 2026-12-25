package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.dto.HrHRequests.ShiftRequestQuery;
import com.cloudflow.hr.domain.entity.HrShiftRequest;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrShiftRequestMapper extends BaseMapper<HrShiftRequest> {

    Page<HrShiftRequest> selectScopedPage(Page<HrShiftRequest> page,
                                          @Param("tenantId") Long tenantId,
                                          @Param("employeeIds") List<Long> employeeIds,
                                          @Param("query") ShiftRequestQuery query);

    Page<HrShiftRequest> selectInvitationsPage(Page<HrShiftRequest> page,
                                               @Param("tenantId") Long tenantId,
                                               @Param("swapEmployeeId") Long swapEmployeeId,
                                               @Param("query") ShiftRequestQuery query);
}
