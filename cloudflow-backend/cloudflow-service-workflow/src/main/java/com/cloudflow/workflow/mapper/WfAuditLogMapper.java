package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos;
import com.cloudflow.workflow.domain.entity.WfAuditLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 不可篡改审计日志 Mapper（仅允许新增与查询，严禁更新与删除）。
 */
@Mapper
public interface WfAuditLogMapper extends BaseMapper<WfAuditLog> {
    IPage<WfAuditLog> selectAuditPage(Page<WfAuditLog> page,
                                      @Param("tenantId") Long tenantId,
                                      @Param("q") MonitorDtos.AuditLogQuery query);
}
