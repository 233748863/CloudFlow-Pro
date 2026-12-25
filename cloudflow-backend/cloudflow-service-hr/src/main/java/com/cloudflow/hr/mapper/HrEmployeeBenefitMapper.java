package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrEmployeeBenefit;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrEmployeeBenefitMapper extends BaseMapper<HrEmployeeBenefit> {

    List<HrEmployeeBenefit> selectEmployeeBenefitList(@Param("tenantId") Long tenantId,
                                                      @Param("employeeId") Long employeeId,
                                                      @Param("status") String status);
}
