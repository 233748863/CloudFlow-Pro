package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.WfAuditLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 审计日志 Mapper
 * 
 * @author CloudFlow
 */
@Mapper
public interface WfAuditLogMapper extends BaseMapper<WfAuditLog> {

    Page<WfAuditLog> selectAuditLogPage(Page<WfAuditLog> page,
                                        @Param("tenantId") Long tenantId,
                                        @Param("operationType") String operationType,
                                        @Param("targetType") String targetType,
                                        @Param("operatorId") String operatorId,
                                        @Param("startTime") LocalDateTime startTime,
                                        @Param("endTime") LocalDateTime endTime);
}
