package com.cloudflow.common.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.domain.SysAuditLogEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 审计日志 Mapper
 */
@Mapper
public interface SysAuditLogMapper extends BaseMapper<SysAuditLogEntity> {

    Page<SysAuditLogEntity> selectAuditLogPage(
            Page<SysAuditLogEntity> page,
            @Param("bizModule") String bizModule,
            @Param("auditName") String auditName,
            @Param("auditField") String auditField,
            @Param("createBy") String createBy,
            @Param("highRisk") Integer highRisk,
            @Param("riskLevel") String riskLevel,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);
}
