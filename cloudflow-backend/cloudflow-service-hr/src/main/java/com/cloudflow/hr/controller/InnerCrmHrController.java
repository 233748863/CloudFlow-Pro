package com.cloudflow.hr.controller;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.client.HrAuthReferenceClient;
import com.cloudflow.hr.client.dto.HrRemoteModels;
import com.cloudflow.hr.domain.dto.HrFieldCodec;
import com.cloudflow.hr.domain.vo.inner.InnerCrmActiveOwnerVO;
import com.cloudflow.hr.domain.vo.inner.InnerCrmCompChangeVO;
import com.cloudflow.hr.domain.vo.inner.InnerCrmCompComponentVO;
import com.cloudflow.hr.domain.vo.inner.InnerCrmPayrollPeriodVO;
import com.cloudflow.hr.mapper.InnerCrmHrMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * HR 供 CRM 服务调用的纯内部接口（解耦 CRM 跨库直查 hr_* 表）。
 */
@RestController
@RequestMapping("/inner/hr/crm")
@RequiredArgsConstructor
public class InnerCrmHrController {

    private static final int BATCH_CHUNK_SIZE = 500;

    private final InnerCrmHrMapper innerCrmHrMapper;
    private final HrAuthReferenceClient authReferenceClient;

    @GetMapping("/payroll-periods")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmPayrollPeriodVO>> listPayrollPeriods(
            @RequestParam(value = "status", required = false) String status) {
        Long tenantId = resolveTenantId();
        List<InnerCrmPayrollPeriodVO> periods = innerCrmHrMapper.selectPayrollPeriods(tenantId, status);
        return R.ok(periods == null ? List.of() : periods);
    }

    @GetMapping("/comp-components")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmCompComponentVO>> listCompComponents(
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "componentType", required = false) String componentType,
            @RequestParam(value = "taxable", required = false) Integer taxable) {
        Long tenantId = resolveTenantId();
        List<InnerCrmCompComponentVO> components = innerCrmHrMapper.selectCompComponents(
                tenantId, status, componentType, taxable);
        return R.ok(components == null ? List.of() : components);
    }

    @PostMapping("/comp-changes/by-ids")
    @RepeatSubmit.Disabled
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmCompChangeVO>> listCompChangesByIds(
            @RequestBody(required = false) List<Long> compChangeIds) {
        List<Long> validIds = normalizeIds(compChangeIds);
        if (validIds.isEmpty()) {
            return R.ok(List.of());
        }
        Long tenantId = resolveTenantId();
        List<InnerCrmCompChangeVO> result = new ArrayList<>();
        for (int start = 0; start < validIds.size(); start += BATCH_CHUNK_SIZE) {
            int end = Math.min(start + BATCH_CHUNK_SIZE, validIds.size());
            List<Long> chunk = validIds.subList(start, end);
            List<InnerCrmCompChangeVO> rows = innerCrmHrMapper.selectCompChangesByIds(tenantId, chunk);
            if (rows != null && !rows.isEmpty()) {
                for (InnerCrmCompChangeVO row : rows) {
                    row.setChangeAmount(HrFieldCodec.parseDecimal(row.getChangeAmountText()));
                    row.setChangeAmountText(null);
                }
                result.addAll(rows);
            }
        }
        return R.ok(result);
    }

    @GetMapping("/employees/active-owners")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmActiveOwnerVO>> listActiveOwners() {
        Long tenantId = resolveTenantId();
        List<InnerCrmActiveOwnerVO> owners = innerCrmHrMapper.selectActiveOwners(tenantId);
        if (owners == null || owners.isEmpty()) {
            return R.ok(List.of());
        }
        Set<Long> userIds = new LinkedHashSet<>();
        Set<Long> deptIds = new LinkedHashSet<>();
        for (InnerCrmActiveOwnerVO owner : owners) {
            if (owner.getUserId() != null) {
                userIds.add(owner.getUserId());
            }
            if (owner.getDeptId() != null) {
                deptIds.add(owner.getDeptId());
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
        Map<Long, String> deptNames = new LinkedHashMap<>();
        if (!deptIds.isEmpty()) {
            HrRemoteModels.DeptQueryReq deptReq = new HrRemoteModels.DeptQueryReq();
            deptReq.setTenantId(tenantId);
            deptReq.setOnlyActive(false);
            deptReq.setDeptIds(new ArrayList<>(deptIds));
            R<List<HrRemoteModels.DeptDetailVO>> deptResp = authReferenceClient.listDepts(deptReq);
            if (deptResp != null && deptResp.isSuccess() && deptResp.getData() != null) {
                for (HrRemoteModels.DeptDetailVO d : deptResp.getData()) {
                    if (d.getDeptId() != null) {
                        deptNames.put(d.getDeptId(), d.getDeptName());
                    }
                }
            }
        }
        List<InnerCrmActiveOwnerVO> result = new ArrayList<>();
        for (InnerCrmActiveOwnerVO owner : owners) {
            if (owner.getUserId() != null && activeUserIds.contains(owner.getUserId())) {
                if (owner.getDeptId() != null) {
                    owner.setDeptName(deptNames.get(owner.getDeptId()));
                }
                result.add(owner);
            }
        }
        return R.ok(result);
    }

    private Long resolveTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            tenantId = UserContext.getTenantId();
        }
        if (tenantId == null || tenantId <= 0) {
            throw new IllegalStateException("HR 内部接口查询缺少租户上下文");
        }
        return tenantId;
    }

    private List<Long> normalizeIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Set<Long> unique = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null && id > 0) {
                unique.add(id);
            }
        }
        return new ArrayList<>(unique);
    }
}
