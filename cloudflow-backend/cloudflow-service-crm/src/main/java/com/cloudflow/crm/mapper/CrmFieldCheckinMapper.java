package com.cloudflow.crm.mapper;

import com.cloudflow.crm.domain.CrmFieldCheckin;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmFieldCheckinMapper {

    int insertCheckin(CrmFieldCheckin checkin);

    List<CrmFieldCheckin> selectCheckins(
            @Param("tenantId") Long tenantId,
            @Param("customerId") Long customerId,
            @Param("userId") Long userId,
            @Param("limit") int limit);
}
