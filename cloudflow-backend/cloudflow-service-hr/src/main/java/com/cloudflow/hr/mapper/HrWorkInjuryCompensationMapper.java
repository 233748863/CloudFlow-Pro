package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrWorkInjuryCompensation;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HrWorkInjuryCompensationMapper extends BaseMapper<HrWorkInjuryCompensation> {

    List<HrWorkInjuryCompensation> selectByInjury(@Param("tenantId") Long tenantId,
                                                  @Param("injuryId") Long injuryId);

    HrWorkInjuryCompensation selectActiveById(@Param("tenantId") Long tenantId,
                                              @Param("id") Long id);

    int markPaid(@Param("tenantId") Long tenantId,
                 @Param("id") Long id,
                 @Param("paidAt") LocalDateTime paidAt,
                 @Param("updateBy") String updateBy,
                 @Param("updateTime") LocalDateTime updateTime);
}
