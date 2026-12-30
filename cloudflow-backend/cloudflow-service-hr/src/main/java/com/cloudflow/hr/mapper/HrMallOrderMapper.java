package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrMallOrder;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;

public interface HrMallOrderMapper extends BaseMapper<HrMallOrder> {

    IPage<HrMallOrder> selectOrderPage(Page<HrMallOrder> page,
                                       @Param("tenantId") Long tenantId,
                                       @Param("orderNo") String orderNo,
                                       @Param("employeeId") Long employeeId,
                                       @Param("status") String status);

    IPage<HrMallOrder> selectInFlightPage(Page<HrMallOrder> page,
                                          @Param("tenantId") Long tenantId,
                                          @Param("employeeId") Long employeeId,
                                          @Param("statuses") Collection<String> statuses);

    int updateStatus(@Param("tenantId") Long tenantId,
                     @Param("id") Long id,
                     @Param("status") String status,
                     @Param("updateTime") LocalDateTime updateTime);

    int markShipped(@Param("tenantId") Long tenantId,
                    @Param("id") Long id,
                    @Param("expressCompany") String expressCompany,
                    @Param("expressNo") String expressNo,
                    @Param("shippedAt") LocalDateTime shippedAt,
                    @Param("updateBy") String updateBy,
                    @Param("updateTime") LocalDateTime updateTime);

    int cancelOrder(@Param("tenantId") Long tenantId,
                    @Param("id") Long id,
                    @Param("cancelReason") String cancelReason,
                    @Param("updateBy") String updateBy,
                    @Param("updateTime") LocalDateTime updateTime);

    int markCompleted(@Param("tenantId") Long tenantId,
                      @Param("id") Long id,
                      @Param("completedAt") LocalDateTime completedAt,
                      @Param("updateBy") String updateBy,
                      @Param("updateTime") LocalDateTime updateTime);

    int bindProcessInstanceIdIfEmpty(@Param("tenantId") Long tenantId,
                                     @Param("id") Long id,
                                     @Param("processInstanceId") String processInstanceId,
                                     @Param("updateTime") LocalDateTime updateTime);
}
