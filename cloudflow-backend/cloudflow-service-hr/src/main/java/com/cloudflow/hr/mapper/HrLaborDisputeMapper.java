package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrLaborDispute;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface HrLaborDisputeMapper extends BaseMapper<HrLaborDispute> {

    IPage<HrLaborDispute> selectDisputePage(Page<HrLaborDispute> page,
                                            @Param("tenantId") Long tenantId,
                                            @Param("disputeNo") String disputeNo,
                                            @Param("applicantEmployeeId") Long applicantEmployeeId,
                                            @Param("disputeType") String disputeType,
                                            @Param("status") String status,
                                            @Param("openedFrom") LocalDate openedFrom,
                                            @Param("openedTo") LocalDate openedTo,
                                            @Param("keyword") String keyword,
                                            @Param("scopeMode") String scopeMode,
                                            @Param("currentUserId") Long currentUserId,
                                            @Param("currentUserName") String currentUserName,
                                            @Param("deptIds") List<Long> deptIds,
                                            @Param("allowedDisputeIds") List<Long> allowedDisputeIds,
                                            @Param("excludedDisputeIds") List<Long> excludedDisputeIds);

    HrLaborDispute selectScopedById(@Param("tenantId") Long tenantId,
                                    @Param("id") Long id,
                                    @Param("scopeMode") String scopeMode,
                                    @Param("currentUserId") Long currentUserId,
                                    @Param("currentUserName") String currentUserName,
                                    @Param("deptIds") List<Long> deptIds,
                                    @Param("allowedDisputeIds") List<Long> allowedDisputeIds,
                                    @Param("excludedDisputeIds") List<Long> excludedDisputeIds);

    int updateStatus(@Param("tenantId") Long tenantId,
                     @Param("id") Long id,
                     @Param("status") String status,
                     @Param("updateTime") LocalDateTime updateTime);

    int closeDispute(@Param("tenantId") Long tenantId,
                     @Param("id") Long id,
                     @Param("closedAt") LocalDate closedAt,
                     @Param("closeReason") String closeReason,
                     @Param("updateBy") String updateBy,
                     @Param("updateTime") LocalDateTime updateTime);

    int bindProcessInstanceIdIfEmpty(@Param("tenantId") Long tenantId,
                                     @Param("id") Long id,
                                     @Param("processInstanceId") String processInstanceId,
                                     @Param("updateTime") LocalDateTime updateTime);
}
