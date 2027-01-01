package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrBankCard;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface HrBankCardMapper extends BaseMapper<HrBankCard> {

    List<HrBankCard> selectByEmployee(@Param("tenantId") Long tenantId,
                                      @Param("employeeId") Long employeeId);

    List<Long> selectEmployeeIdsWithActiveCard(@Param("tenantId") Long tenantId,
                                               @Param("employeeIds") Collection<Long> employeeIds);

    int resetOtherPrimary(@Param("tenantId") Long tenantId,
                          @Param("employeeId") Long employeeId,
                          @Param("keepId") Long keepId,
                          @Param("updateTime") LocalDateTime updateTime);

    int softDeleteById(@Param("tenantId") Long tenantId,
                       @Param("id") Long id,
                       @Param("updateBy") String updateBy,
                       @Param("updateTime") LocalDateTime updateTime);
}
