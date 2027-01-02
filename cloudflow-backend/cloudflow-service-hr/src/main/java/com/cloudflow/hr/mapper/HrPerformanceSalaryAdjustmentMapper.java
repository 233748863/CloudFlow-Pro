package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrPerformanceSalaryAdjustment;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HrPerformanceSalaryAdjustmentMapper extends BaseMapper<HrPerformanceSalaryAdjustment> {

    List<HrPerformanceSalaryAdjustment> selectAdjustmentList(@Param("tenantId") Long tenantId,
                                                             @Param("objectiveId") Long objectiveId,
                                                             @Param("employeeId") Long employeeId,
                                                             @Param("status") String status);

    List<HrPerformanceSalaryAdjustment> selectByObjectiveIdOrderDesc(@Param("objectiveId") Long objectiveId);

    int updateStatusByCompChangeId(@Param("tenantId") Long tenantId,
                                   @Param("compChangeId") Long compChangeId,
                                   @Param("status") String status,
                                   @Param("updateTime") LocalDateTime updateTime);
}
