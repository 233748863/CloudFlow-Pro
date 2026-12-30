package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.VehicleViolation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

@Mapper
public interface VehicleViolationMapper extends BaseMapper<VehicleViolation> {

    Page<VehicleViolation> selectViolationPage(Page<VehicleViolation> page,
                                               @Param("vehicleId") Long vehicleId,
                                               @Param("usageId") Long usageId,
                                               @Param("status") String status);

    List<VehicleViolation> selectByVehicleId(@Param("vehicleId") Long vehicleId,
                                             @Param("limit") Integer limit);

    long countByStatuses(@Param("statuses") Collection<String> statuses);

    long countByVehicleAndStatuses(@Param("vehicleId") Long vehicleId,
                                   @Param("statuses") Collection<String> statuses);
}
