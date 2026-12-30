package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.crm.domain.CrmReceivable;
import com.cloudflow.crm.domain.vo.CrmReceivableVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Mapper
public interface CrmReceivableMapper extends BaseMapper<CrmReceivable> {

    CrmReceivable lockById(@Param("id") Long id);
    CrmReceivable lockAccessible(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("dataScope") DataScope dataScope);
    int writeOwner(@Param("record") CrmReceivable record, @Param("expectedVersion") Integer expectedVersion);
    int writePlan(@Param("record") CrmReceivable record, @Param("expectedVersion") Integer expectedVersion);
    int writeSettlement(@Param("record") CrmReceivable record, @Param("expectedVersion") Integer expectedVersion);
    int deletePlan(@Param("record") CrmReceivable record, @Param("expectedVersion") Integer expectedVersion);

    Page<CrmReceivable> selectPageByDataScope(Page<CrmReceivable> page,
                                              @Param("query") CrmReceivable query,
                                              @Param("dataScope") DataScope dataScope);

    Page<CrmReceivableVO> selectVoPageByDataScope(Page<CrmReceivableVO> page,
                                                  @Param("query") CrmReceivable query,
                                                  @Param("dataScope") DataScope dataScope);

    CrmReceivable selectByIdWithDataScope(@Param("receivableId") Long receivableId,
                                          @Param("dataScope") DataScope dataScope);

    CrmReceivableVO selectVoByIdWithDataScope(@Param("receivableId") Long receivableId,
                                              @Param("dataScope") DataScope dataScope);

    List<CrmReceivable> selectAttributedReceivedByCustomerIds(@Param("tenantId") Long tenantId,
                                                              @Param("customerIds") Collection<Long> customerIds);

    List<CrmReceivable> selectOutstandingByCustomerIds(@Param("tenantId") Long tenantId,
                                                       @Param("customerIds") List<Long> customerIds,
                                                       @Param("limit") int limit);

    List<CrmReceivable> selectOverdueByCustomerIds(@Param("tenantId") Long tenantId,
                                                   @Param("customerIds") List<Long> customerIds,
                                                   @Param("today") LocalDate today,
                                                   @Param("limit") int limit);

    List<CrmReceivable> selectUnreceivedByOwnerId(@Param("tenantId") Long tenantId,
                                                  @Param("ownerId") Long ownerId);

    List<CrmReceivable> selectDueBeforeOrOn(@Param("tenantId") Long tenantId,
                                            @Param("windowEnd") LocalDate windowEnd);

    List<CrmReceivable> selectByCustomerIdOrderByDueAsc(@Param("customerId") Long customerId);

    long countUnpaidByCustomerId(@Param("customerId") Long customerId);

    List<CrmReceivable> selectPositiveOutstandingByCustomerIds(@Param("customerIds") Collection<Long> customerIds);

    long countByOwnerId(@Param("ownerId") Long ownerId);
}
