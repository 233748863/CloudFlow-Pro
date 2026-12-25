package com.cloudflow.auth.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.vo.LogTrendPointVO;
import com.cloudflow.auth.domain.vo.SysAuditLogVO;
import com.cloudflow.auth.domain.vo.SysLoginLogVO;
import com.cloudflow.auth.domain.vo.SysOperationLogVO;
import com.cloudflow.auth.mapper.SysUserLoginHistoryMapper;
import com.cloudflow.common.audit.domain.SysAuditLogEntity;
import com.cloudflow.common.audit.mapper.SysAuditLogMapper;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.log.domain.LogTrendAggregate;
import com.cloudflow.common.log.domain.SysLogEntity;
import com.cloudflow.common.log.mapper.SysLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 统一日志查询服务（操作日志 / 登录历史 / 审计日志，100% XML 驱动与强类型 VO 返回）。
 */
@Service
@RequiredArgsConstructor
public class SysLogQueryService {

    private final SysLogMapper sysLogMapper;
    private final SysUserLoginHistoryMapper loginHistoryMapper;
    private final SysAuditLogMapper sysAuditLogMapper;

    public PageResult<SysOperationLogVO> operationLogPage(
            int pageNum, int pageSize, String logType, String title,
            String createBy, String startTime, String endTime) {
        int safePage = Math.max(1, pageNum);
        int safeSize = Math.min(Math.max(1, pageSize), 200);
        Page<SysLogEntity> page = sysLogMapper.selectOperationLogPage(
                new Page<>(safePage, safeSize),
                blankToNull(title),
                blankToNull(createBy),
                blankToNull(logType),
                null,
                parseStart(startTime),
                parseEnd(endTime));
        List<SysOperationLogVO> items = page.getRecords().stream().map(this::toOperationLogVO).toList();
        return new PageResult<>(items, page.getTotal(), safePage, safeSize);
    }

    public SysOperationLogVO operationLogById(Long id) {
        SysLogEntity entity = sysLogMapper.selectById(id);
        if (entity == null) {
            throw new ServiceException("操作日志不存在", 404);
        }
        return toOperationLogVO(entity);
    }

    public List<LogTrendPointVO> operationLogTrend() {
        LocalDateTime startTime = LocalDate.now().minusDays(29).atStartOfDay();
        List<LogTrendAggregate> rows = sysLogMapper.selectOperationLogTrend(startTime);
        Map<String, LogTrendAggregate> byDate = new HashMap<>();
        for (LogTrendAggregate row : rows) {
            if (row.getDate() != null) {
                byDate.put(row.getDate(), row);
            }
        }
        List<LogTrendPointVO> result = new ArrayList<>(30);
        for (int i = 29; i >= 0; i--) {
            String dateStr = LocalDate.now().minusDays(i).toString();
            LogTrendAggregate agg = byDate.get(dateStr);
            long success = agg != null && agg.getSuccess() != null ? agg.getSuccess() : 0L;
            long fail = agg != null && agg.getFail() != null ? agg.getFail() : 0L;
            result.add(new LogTrendPointVO(dateStr, success, fail));
        }
        return result;
    }

    public PageResult<SysLoginLogVO> loginLogPage(
            int pageNum, int pageSize, String username, String loginIp,
            String startTime, String endTime) {
        int safePage = Math.max(1, pageNum);
        int safeSize = Math.min(Math.max(1, pageSize), 200);
        Page<SysLoginLogVO> page = loginHistoryMapper.selectLoginHistoryPage(
                new Page<>(safePage, safeSize),
                blankToNull(username),
                blankToNull(loginIp),
                parseStart(startTime),
                parseEnd(endTime));
        return new PageResult<>(page.getRecords(), page.getTotal(), safePage, safeSize);
    }

    public SysLoginLogVO loginLogById(Long id) {
        SysLoginLogVO vo = loginHistoryMapper.selectLoginHistoryById(id);
        if (vo == null) {
            throw new ServiceException("登录日志不存在", 404);
        }
        return vo;
    }

    public List<LogTrendPointVO> loginLogTrend() {
        LocalDateTime startTime = LocalDate.now().minusDays(29).atStartOfDay();
        List<LogTrendPointVO> rows = loginHistoryMapper.selectLoginHistoryTrend(startTime);
        Map<String, LogTrendPointVO> byDate = new HashMap<>();
        for (LogTrendPointVO row : rows) {
            if (row.getDate() != null) {
                byDate.put(row.getDate(), row);
            }
        }
        List<LogTrendPointVO> result = new ArrayList<>(30);
        for (int i = 29; i >= 0; i--) {
            String dateStr = LocalDate.now().minusDays(i).toString();
            LogTrendPointVO agg = byDate.get(dateStr);
            long success = agg != null && agg.getSuccess() != null ? agg.getSuccess() : 0L;
            long fail = agg != null && agg.getFail() != null ? agg.getFail() : 0L;
            result.add(new LogTrendPointVO(dateStr, success, fail));
        }
        return result;
    }

    public PageResult<SysAuditLogVO> auditLogPage(
            int pageNum, int pageSize, String bizModule, String auditName,
            String auditField, String createBy, Integer highRisk, String riskLevel,
            String startTime, String endTime) {
        int safePage = Math.max(1, pageNum);
        int safeSize = Math.min(Math.max(1, pageSize), 200);
        Page<SysAuditLogEntity> page = sysAuditLogMapper.selectAuditLogPage(
                new Page<>(safePage, safeSize),
                blankToNull(bizModule),
                blankToNull(auditName),
                blankToNull(auditField),
                blankToNull(createBy),
                highRisk,
                blankToNull(riskLevel),
                parseStart(startTime),
                parseEnd(endTime));
        List<SysAuditLogVO> items = page.getRecords().stream().map(this::toAuditLogVO).toList();
        return new PageResult<>(items, page.getTotal(), safePage, safeSize);
    }

    public SysAuditLogVO auditLogById(Long id) {
        SysAuditLogEntity entity = sysAuditLogMapper.selectById(id);
        if (entity == null) {
            throw new ServiceException("审计日志不存在", 404);
        }
        return toAuditLogVO(entity);
    }

    public SysOperationLogVO toOperationLogVO(SysLogEntity entity) {
        SysOperationLogVO vo = new SysOperationLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private SysAuditLogVO toAuditLogVO(SysAuditLogEntity entity) {
        SysAuditLogVO vo = new SysAuditLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private LocalDateTime parseStart(String dateStr) {
        return StringUtils.hasText(dateStr) ? LocalDate.parse(dateStr.trim()).atStartOfDay() : null;
    }

    private LocalDateTime parseEnd(String dateStr) {
        return StringUtils.hasText(dateStr) ? LocalDate.parse(dateStr.trim()).atTime(LocalTime.MAX) : null;
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
