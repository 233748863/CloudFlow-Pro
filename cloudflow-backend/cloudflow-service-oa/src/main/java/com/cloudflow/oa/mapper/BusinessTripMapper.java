package com.cloudflow.oa.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datasource.constants.DsConstants;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.oa.domain.BusinessTrip;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;

/**
 * 出差申请 Mapper 接口
 */
@DS(DsConstants.MASTER)
@Mapper
public interface BusinessTripMapper extends BaseMapper<BusinessTrip> {

    IPage<BusinessTrip> selectPageByDataScope(Page<BusinessTrip> page,
                                              @Param("query") BusinessTrip query,
                                              @Param("dataScope") DataScope dataScope);

    BusinessTrip selectByIdWithDataScope(@Param("id") Long id,
                                         @Param("dataScope") DataScope dataScope);

    /**
     * 获取今日最大出差单号序号
     */
    Integer getTodayMaxSeq();

    int softDeleteLocked(@Param("id") Long id,
                         @Param("tenantId") Long tenantId,
                         @Param("expectedVersion") Integer expectedVersion,
                         @Param("updateBy") String updateBy,
                         @Param("updateTime") LocalDateTime updateTime);

    int bindInstance(@Param("id") Long id,
                     @Param("reservation") String reservation,
                     @Param("instanceId") String instanceId,
                     @Param("updateTime") LocalDateTime updateTime);

    int updateStatusByInstance(@Param("id") Long id,
                               @Param("instanceId") String instanceId,
                               @Param("status") String status,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);

    int cancelForOffboard(@Param("tenantId") Long tenantId,
                          @Param("id") Long id,
                          @Param("cancellableStatuses") Collection<String> cancellableStatuses,
                          @Param("targetStatus") String targetStatus,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);

    long countBlockingByUserId(@Param("userId") Long userId,
                               @Param("statuses") Collection<String> statuses);
}
