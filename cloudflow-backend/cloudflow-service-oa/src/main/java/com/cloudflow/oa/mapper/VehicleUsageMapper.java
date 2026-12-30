package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.VehicleUsage;
import com.cloudflow.oa.domain.vo.VehicleScheduleItemVO;
import com.cloudflow.oa.domain.vo.VehicleUsageVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 用车申请 Mapper 接口
 */
@Mapper
public interface VehicleUsageMapper extends BaseMapper<VehicleUsage> {

    IPage<VehicleUsageVO> selectUsagePage(Page<VehicleUsageVO> page,
                                          @Param("query") VehicleUsage query,
                                          @Param("visibleApplicantIds") List<Long> visibleApplicantIds);

    VehicleUsageVO selectUsageDetail(@Param("usageId") Long usageId);

    VehicleUsageVO selectCurrentUsageByVehicleId(@Param("vehicleId") Long vehicleId);

    VehicleUsageVO selectNextUsageByVehicleId(@Param("vehicleId") Long vehicleId);

    List<VehicleUsageVO> selectRecentUsagesByVehicleId(@Param("vehicleId") Long vehicleId,
                                                       @Param("limit") Integer limit);

    List<VehicleScheduleItemVO> selectSchedule(@Param("vehicleId") Long vehicleId,
                                               @Param("startDate") LocalDateTime startDate,
                                               @Param("endDate") LocalDateTime endDate);

    long countConflictingUsages(@Param("vehicleId") Long vehicleId,
                                @Param("startTime") LocalDateTime startTime,
                                @Param("endTime") LocalDateTime endTime);

    int bindProcessInstance(@Param("usageId") Long usageId,
                            @Param("reservation") String reservation,
                            @Param("instanceId") String instanceId);

    int updateStatusByInstance(@Param("usageId") Long usageId,
                               @Param("instanceId") String instanceId,
                               @Param("status") String status,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);

    int cancelForOffboard(@Param("tenantId") Long tenantId,
                          @Param("usageId") Long usageId,
                          @Param("cancellableStatuses") Collection<String> cancellableStatuses,
                          @Param("targetStatus") String targetStatus,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);

    long countBlockingByApplicantId(@Param("applicantId") Long applicantId,
                                    @Param("statuses") Collection<String> statuses);
}
