package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrTaxProfile;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrTaxProfileMapper extends BaseMapper<HrTaxProfile> {

    List<HrTaxProfile> selectTaxProfileList(@Param("tenantId") Long tenantId,
                                            @Param("employeeId") Long employeeId,
                                            @Param("status") String status);

    long countByEmployeeExcluding(@Param("tenantId") Long tenantId,
                                  @Param("employeeId") Long employeeId,
                                  @Param("excludeId") Long excludeId);
}
