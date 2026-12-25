package com.cloudflow.crm.mapper;

import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.crm.domain.CrmTargetListMember;
import com.cloudflow.crm.domain.dto.CrmAudienceCondition;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmAudienceMapper {

    List<CrmTargetListMember> queryCustomers(
            @Param("condition") CrmAudienceCondition condition,
            @Param("territoryIds") List<Long> territoryIds,
            @Param("dataScope") DataScope dataScope);

    List<CrmTargetListMember> queryLeads(
            @Param("condition") CrmAudienceCondition condition,
            @Param("territoryIds") List<Long> territoryIds,
            @Param("dataScope") DataScope dataScope);

    List<CrmTargetListMember> queryContacts(
            @Param("condition") CrmAudienceCondition condition,
            @Param("territoryIds") List<Long> territoryIds,
            @Param("dataScope") DataScope dataScope);
}
