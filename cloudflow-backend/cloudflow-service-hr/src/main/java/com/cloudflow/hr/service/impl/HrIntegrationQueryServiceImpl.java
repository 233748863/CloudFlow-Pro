package com.cloudflow.hr.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.domain.vo.HrApprovalJobLevelVO;
import com.cloudflow.hr.domain.vo.HrDeptSummaryVO;
import com.cloudflow.hr.domain.vo.HrEmployeeSummaryVO;
import com.cloudflow.hr.mapper.HrDirectoryMapper;
import com.cloudflow.hr.service.IHrIntegrationQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 对其它微服务暴露员工 / 部门的轻量查询。
 */
@Service
@RequiredArgsConstructor
public class HrIntegrationQueryServiceImpl implements IHrIntegrationQueryService {

    private final HrDirectoryMapper directoryMapper;

    @Override
    public List<HrApprovalJobLevelVO> listApprovalJobLevels(Collection<Long> userIds) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("职级查询缺少租户上下文");
        }
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        if (userIds.stream().anyMatch(userId -> userId == null || userId <= 0)) {
            throw new IllegalArgumentException("职级查询的用户编号无效");
        }
        return directoryMapper.listApprovalJobLevels(tenantId, userIds.stream().distinct().toList());
    }

    @Override
    public Optional<HrEmployeeSummaryVO> findEmployee(Long employeeId) {
        if (employeeId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(withActive(directoryMapper.findEmployee(tenantId(), employeeId)));
    }

    @Override
    public Optional<HrEmployeeSummaryVO> findEmployeeByUserId(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(withActive(directoryMapper.findEmployeeByUserId(tenantId(), userId)));
    }

    @Override
    public List<HrEmployeeSummaryVO> listEmployees(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return directoryMapper.listEmployees(tenantId(), ids).stream().map(this::withActive).toList();
    }

    @Override
    public List<HrEmployeeSummaryVO> listEmployeesByUserIds(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        return directoryMapper.listEmployeesByUserIds(tenantId(), userIds).stream().map(this::withActive).toList();
    }

    @Override
    public List<HrDeptSummaryVO> listDepartments(Collection<Long> deptIds) {
        return directoryMapper.listDepartments(tenantId(), deptIds);
    }

    private long tenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            tenantId = UserContext.getTenantId();
        }
        if (tenantId == null || tenantId <= 0) {
            throw new IllegalStateException("员工及部门查询缺少租户上下文");
        }
        return tenantId;
    }

    private HrEmployeeSummaryVO withActive(HrEmployeeSummaryVO vo) {
        if (vo == null) {
            return null;
        }
        vo.setActive(isActive(vo.getStatus()));
        return vo;
    }

    private static boolean isActive(String status) {
        if (status == null) {
            return false;
        }
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "ACTIVE", "REGULAR", "PROBATION", "ON_LEAVE" -> true;
            default -> false;
        };
    }
}
