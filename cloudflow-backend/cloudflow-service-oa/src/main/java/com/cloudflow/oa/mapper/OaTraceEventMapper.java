package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaTraceEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 链路事件 Mapper。
 */
@Mapper
public interface OaTraceEventMapper extends BaseMapper<OaTraceEvent> {

    List<OaTraceEvent> selectBoundApprovalSnapshots(@Param("tenantId") Long tenantId,
                                                    @Param("businessType") String businessType,
                                                    @Param("businessId") Long businessId,
                                                    @Param("instanceId") String instanceId);

    List<OaTraceEvent> selectByBusiness(@Param("tenantId") Long tenantId,
                                        @Param("businessType") String businessType,
                                        @Param("businessId") Long businessId,
                                        @Param("limit") Integer limit);

    List<OaTraceEvent> selectListByBusinessAsc(@Param("businessType") String businessType,
                                               @Param("businessId") Long businessId);

    List<OaTraceEvent> selectListByRelatedAsc(@Param("relatedType") String relatedType,
                                              @Param("relatedId") Long relatedId);

    List<OaTraceEvent> selectListByFilterAsc(@Param("businessType") String businessType,
                                             @Param("businessId") Long businessId,
                                             @Param("relatedType") String relatedType,
                                             @Param("relatedId") Long relatedId,
                                             @Param("limit") int limit);

    List<OaTraceEvent> selectRecent(@Param("limit") int limit);

    Page<OaTraceEvent> selectAuditEventPage(Page<OaTraceEvent> page,
                                            @Param("businessType") String businessType,
                                            @Param("businessId") Long businessId,
                                            @Param("eventType") String eventType,
                                            @Param("operatorName") String operatorName,
                                            @Param("beginTime") LocalDateTime beginTime,
                                            @Param("endTime") LocalDateTime endTime);

    OaTraceEvent selectPreviousEvent(@Param("businessType") String businessType,
                                     @Param("businessId") Long businessId,
                                     @Param("eventTime") LocalDateTime eventTime,
                                     @Param("id") Long id);
}
