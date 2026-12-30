package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.crm.domain.CrmServiceTicket;
import com.cloudflow.crm.domain.dto.CrmServiceTicketQueryDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CrmServiceTicketMapper extends BaseMapper<CrmServiceTicket> {

    CrmServiceTicket lockById(@Param("id") Long id);

    java.util.List<Long> selectActiveSlaTicketIds();

    java.util.List<CrmServiceTicket> selectSlaReportTickets(@Param("query") com.cloudflow.crm.domain.dto.CrmSlaReportQuery query,
            @Param("dataScope") DataScope dataScope);

    Page<CrmServiceTicket> selectPageByDataScope(Page<CrmServiceTicket> page,
                                                 @Param("query") CrmServiceTicketQueryDTO query,
                                                 @Param("dataScope") DataScope dataScope);

    CrmServiceTicket selectByIdWithDataScope(@Param("ticketId") Long ticketId,
                                             @Param("dataScope") DataScope dataScope);

    List<CrmServiceTicket> selectHighSeverityOpenByCustomerIds(@Param("tenantId") Long tenantId,
                                                               @Param("customerIds") List<Long> customerIds,
                                                               @Param("limit") int limit);

    List<CrmServiceTicket> selectSlaRiskOpenByCustomerIds(@Param("tenantId") Long tenantId,
                                                          @Param("customerIds") List<Long> customerIds,
                                                          @Param("now") LocalDateTime now,
                                                          @Param("limit") int limit);

    List<CrmServiceTicket> selectByCustomerIdOrderByUpdateDesc(@Param("customerId") Long customerId);

    List<CrmServiceTicket> selectOpenByOwnerId(@Param("ownerId") Long ownerId);

    int reassignOwnerBatch(@Param("fromOwnerId") Long fromOwnerId,
                           @Param("toOwnerId") Long toOwnerId,
                           @Param("toOwnerName") String toOwnerName,
                           @Param("updateBy") String updateBy,
                           @Param("updateTime") LocalDateTime updateTime);

    int reassignOwnerById(@Param("ticketId") Long ticketId,
                          @Param("fromOwnerId") Long fromOwnerId,
                          @Param("toOwnerId") Long toOwnerId,
                          @Param("toOwnerName") String toOwnerName,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);

    long countBySlaPolicyId(@Param("slaPolicyId") Long slaPolicyId);

    long countByOwnerId(@Param("ownerId") Long ownerId);
}
