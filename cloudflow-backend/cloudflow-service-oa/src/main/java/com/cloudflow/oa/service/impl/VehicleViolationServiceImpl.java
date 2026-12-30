package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.oa.domain.VehicleViolation;
import com.cloudflow.oa.mapper.VehicleViolationMapper;
import com.cloudflow.oa.service.IVehicleViolationService;
import com.cloudflow.common.audit.annotation.Audit;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class VehicleViolationServiceImpl extends ServiceImpl<VehicleViolationMapper, VehicleViolation>
        implements IVehicleViolationService {

    @Override
    public PageResult<VehicleViolation> queryPage(VehicleViolation violation, PageQuery pageQuery) {
        String status = violation.getStatus() != null && !violation.getStatus().isBlank()
                ? violation.getStatus() : null;
        return PageResult.build(baseMapper.selectViolationPage(
                pageQuery.build(), violation.getVehicleId(), violation.getUsageId(), status));
    }

    @Override
    public List<VehicleViolation> listByVehicleId(Long vehicleId, Integer limit) {
        return baseMapper.selectByVehicleId(vehicleId, limit);
    }

    @Override
    public long countByStatuses(List<String> statuses) {
        if (statuses == null || statuses.isEmpty()) {
            return 0L;
        }
        return baseMapper.countByStatuses(statuses);
    }
}
