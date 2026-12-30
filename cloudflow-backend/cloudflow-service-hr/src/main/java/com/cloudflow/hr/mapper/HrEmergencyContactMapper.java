package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrEmergencyContact;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrEmergencyContactMapper extends BaseMapper<HrEmergencyContact> {

    HrEmergencyContact selectScopedById(@Param("tenantId") Long tenantId,
                                        @Param("id") Long id);

    List<HrEmergencyContact> selectByEmployee(@Param("tenantId") Long tenantId,
                                              @Param("employeeId") Long employeeId);
}
