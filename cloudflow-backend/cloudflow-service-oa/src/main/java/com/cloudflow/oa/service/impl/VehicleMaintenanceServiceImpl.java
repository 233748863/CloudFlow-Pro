package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.oa.domain.VehicleMaintenance;
import com.cloudflow.oa.mapper.VehicleMaintenanceMapper;
import com.cloudflow.oa.service.IVehicleMaintenanceService;
import com.cloudflow.common.audit.annotation.Audit;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class VehicleMaintenanceServiceImpl extends ServiceImpl<VehicleMaintenanceMapper, VehicleMaintenance>
        implements IVehicleMaintenanceService {

    @Override
    public PageResult<VehicleMaintenance> queryPage(VehicleMaintenance maintenance, PageQuery pageQuery) {
        String status = maintenance.getStatus() != null && !maintenance.getStatus().isBlank()
                ? maintenance.getStatus() : null;
        return PageResult.build(baseMapper.selectMaintenancePage(
                pageQuery.build(), maintenance.getVehicleId(), status));
    }

    @Override
    public List<VehicleMaintenance> listByVehicleId(Long vehicleId, Integer limit) {
        return baseMapper.selectByVehicleId(vehicleId, limit);
    }
}
