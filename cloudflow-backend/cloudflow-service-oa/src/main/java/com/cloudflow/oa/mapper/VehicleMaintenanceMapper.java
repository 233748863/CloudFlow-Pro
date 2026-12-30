package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.VehicleMaintenance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface VehicleMaintenanceMapper extends BaseMapper<VehicleMaintenance> {

    Page<VehicleMaintenance> selectMaintenancePage(Page<VehicleMaintenance> page,
                                                   @Param("vehicleId") Long vehicleId,
                                                   @Param("status") String status);

    List<VehicleMaintenance> selectByVehicleId(@Param("vehicleId") Long vehicleId,
                                               @Param("limit") Integer limit);
}
