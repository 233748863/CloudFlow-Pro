package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.VehicleFuelLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * OA-P0-1 车辆油耗 Mapper。
 */
@Mapper
public interface VehicleFuelLogMapper extends BaseMapper<VehicleFuelLog> {

    Page<VehicleFuelLog> selectFuelLogPage(Page<VehicleFuelLog> page,
                                           @Param("vehicleId") Long vehicleId,
                                           @Param("startDate") LocalDate startDate,
                                           @Param("endDate") LocalDate endDate);

    List<VehicleFuelLog> selectRecentByVehicleId(@Param("vehicleId") Long vehicleId,
                                                 @Param("limit") int limit);

    VehicleFuelLog selectPreviousWithEndMileage(@Param("vehicleId") Long vehicleId,
                                                @Param("fuelDate") LocalDate fuelDate,
                                                @Param("excludeId") Long excludeId);

    List<VehicleFuelLog> selectRecentConsumptionHistory(@Param("vehicleId") Long vehicleId,
                                                        @Param("excludeId") Long excludeId,
                                                        @Param("limit") int limit);

    List<VehicleFuelLog> selectStatsLogs(@Param("vehicleId") Long vehicleId,
                                         @Param("sinceDate") LocalDate sinceDate);
}
