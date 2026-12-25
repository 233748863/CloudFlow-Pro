package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrGrievance;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface HrGrievanceMapper extends BaseMapper<HrGrievance> {

    List<HrGrievance> selectDisputeSources(@Param("tenantId") Long tenantId, @Param("disputeId") Long disputeId);

    List<Map<String, Object>> selectHrUsers(@Param("tenantId") Long tenantId);

    List<Map<String, Object>> selectHandlers(@Param("tenantId") Long tenantId);

    IPage<HrGrievance> selectGrievancePage(Page<HrGrievance> page,
                                           @Param("tenantId") Long tenantId,
                                           @Param("userId") Long userId,
                                           @Param("mine") boolean mine,
                                           @Param("myEmployeeId") Long myEmployeeId,
                                           @Param("isHr") boolean isHr,
                                           @Param("status") String status,
                                           @Param("grievanceType") String grievanceType,
                                           @Param("deptId") Long deptId,
                                           @Param("handlerId") Long handlerId);

    List<HrGrievance> selectGrievanceList(@Param("tenantId") Long tenantId,
                                          @Param("userId") Long userId,
                                          @Param("mine") boolean mine,
                                          @Param("myEmployeeId") Long myEmployeeId,
                                          @Param("isHr") boolean isHr,
                                          @Param("status") String status,
                                          @Param("grievanceType") String grievanceType,
                                          @Param("deptId") Long deptId,
                                          @Param("handlerId") Long handlerId);

    List<HrGrievance> selectSubmittedList(@Param("tenantId") Long tenantId);

    long countActiveByEmployee(@Param("tenantId") Long tenantId,
                               @Param("employeeId") Long employeeId);
}
