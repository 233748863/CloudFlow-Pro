package com.cloudflow.hr.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.client.HrAuthReferenceClient;
import com.cloudflow.hr.client.dto.HrRemoteModels;
import com.cloudflow.hr.domain.vo.HrApprovalJobLevelVO;
import com.cloudflow.hr.domain.vo.HrDeptSummaryVO;
import com.cloudflow.hr.domain.vo.HrEmployeeSummaryVO;
import com.cloudflow.hr.domain.vo.HrReferenceEmployeeVO;
import com.cloudflow.hr.domain.vo.HrReferencePositionVO;
import com.cloudflow.hr.mapper.HrDirectoryMapper;
import com.cloudflow.hr.service.IHrIntegrationQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 对其它微服务暴露员工 / 部门的轻量查询。
 */
@Service
@RequiredArgsConstructor
public class HrIntegrationQueryServiceImpl implements IHrIntegrationQueryService {

    private final HrDirectoryMapper directoryMapper;
    private final HrAuthReferenceClient authReferenceClient;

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
        long tenant = tenantId();
        HrEmployeeSummaryVO vo = directoryMapper.findEmployee(tenant, employeeId);
        if (vo == null) {
            return Optional.empty();
        }
        hydrateEmployees(tenant, List.of(vo));
        return Optional.of(withActive(vo));
    }

    @Override
    public Optional<HrEmployeeSummaryVO> findEmployeeByUserId(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        long tenant = tenantId();
        HrEmployeeSummaryVO vo = directoryMapper.findEmployeeByUserId(tenant, userId);
        if (vo == null) {
            return Optional.empty();
        }
        hydrateEmployees(tenant, List.of(vo));
        return Optional.of(withActive(vo));
    }

    @Override
    public List<HrEmployeeSummaryVO> listEmployees(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        long tenant = tenantId();
        List<HrEmployeeSummaryVO> list = directoryMapper.listEmployees(tenant, ids);
        hydrateEmployees(tenant, list);
        return list.stream().map(this::withActive).toList();
    }

    @Override
    public List<HrEmployeeSummaryVO> listEmployeesByUserIds(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        long tenant = tenantId();
        List<HrEmployeeSummaryVO> list = directoryMapper.listEmployeesByUserIds(tenant, userIds);
        hydrateEmployees(tenant, list);
        return list.stream().map(this::withActive).toList();
    }

    @Override
    public List<HrDeptSummaryVO> listDepartments(Collection<Long> deptIds) {
        long tenant = tenantId();
        HrRemoteModels.DeptQueryReq req = new HrRemoteModels.DeptQueryReq();
        req.setTenantId(tenant);
        req.setOnlyActive(false);
        if (deptIds != null && !deptIds.isEmpty()) {
            req.setDeptIds(deptIds.stream().filter(Objects::nonNull).distinct().toList());
        }
        R<List<HrRemoteModels.DeptDetailVO>> resp = authReferenceClient.listDepts(req);
        List<HrRemoteModels.DeptDetailVO> rows = resp != null && resp.isSuccess() && resp.getData() != null
                ? resp.getData() : List.of();
        List<HrDeptSummaryVO> result = new ArrayList<>(rows.size());
        for (HrRemoteModels.DeptDetailVO row : rows) {
            HrDeptSummaryVO vo = new HrDeptSummaryVO();
            vo.setDeptId(row.getDeptId());
            vo.setDeptName(row.getDeptName());
            vo.setParentId(row.getParentId());
            vo.setStatus(row.getStatus());
            result.add(vo);
        }
        return result;
    }

    private void hydrateEmployees(long tenantId, List<HrEmployeeSummaryVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Set<Long> userIds = new LinkedHashSet<>();
        Set<Long> deptIds = new LinkedHashSet<>();
        for (HrEmployeeSummaryVO vo : list) {
            if (vo.getUserId() != null) {
                userIds.add(vo.getUserId());
            }
            if (vo.getDeptId() != null) {
                deptIds.add(vo.getDeptId());
            }
        }
        Set<Long> activeUserIds = new LinkedHashSet<>();
        if (!userIds.isEmpty()) {
            HrRemoteModels.UserIdsReq userReq = new HrRemoteModels.UserIdsReq();
            userReq.setTenantId(tenantId);
            userReq.setUserIds(new ArrayList<>(userIds));
            userReq.setIncludeInactive(false);
            R<List<HrRemoteModels.UserOptionVO>> userResp = authReferenceClient.listUsersByIds(userReq);
            if (userResp != null && userResp.isSuccess() && userResp.getData() != null) {
                for (HrRemoteModels.UserOptionVO u : userResp.getData()) {
                    if (u.getUserId() != null) {
                        activeUserIds.add(u.getUserId());
                    }
                }
            }
        }
        Map<Long, HrRemoteModels.DeptDetailVO> deptMap = new LinkedHashMap<>();
        if (!deptIds.isEmpty()) {
            HrRemoteModels.DeptQueryReq deptReq = new HrRemoteModels.DeptQueryReq();
            deptReq.setTenantId(tenantId);
            deptReq.setOnlyActive(false);
            deptReq.setDeptIds(new ArrayList<>(deptIds));
            R<List<HrRemoteModels.DeptDetailVO>> deptResp = authReferenceClient.listDepts(deptReq);
            if (deptResp != null && deptResp.isSuccess() && deptResp.getData() != null) {
                for (HrRemoteModels.DeptDetailVO d : deptResp.getData()) {
                    if (d.getDeptId() != null) {
                        deptMap.put(d.getDeptId(), d);
                    }
                }
            }
        }
        for (HrEmployeeSummaryVO vo : list) {
            vo.setUserEnabled(vo.getUserId() != null && activeUserIds.contains(vo.getUserId()));
            HrRemoteModels.DeptDetailVO dept = vo.getDeptId() == null ? null : deptMap.get(vo.getDeptId());
            if (dept != null) {
                vo.setDeptName(dept.getDeptName());
                vo.setDepartmentEnabled(Integer.valueOf(0).equals(dept.getDeleted()) && "0".equals(dept.getStatus()));
            } else {
                vo.setDepartmentEnabled(false);
            }
        }
    }

    @Override
    public List<HrReferenceEmployeeVO> listReferenceEmployees(Long tenantId, boolean onlyActive, Long employeeId) {
        long resolvedTenant = tenantId != null && tenantId > 0 ? tenantId : tenantId();
        return directoryMapper.listReferenceEmployees(resolvedTenant, onlyActive, employeeId);
    }

    @Override
    public List<HrReferencePositionVO> listReferencePositions(Long tenantId, boolean onlyActive, Long positionId) {
        long resolvedTenant = tenantId != null && tenantId > 0 ? tenantId : tenantId();
        return directoryMapper.listReferencePositions(resolvedTenant, onlyActive, positionId);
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
