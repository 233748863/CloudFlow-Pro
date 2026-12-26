package com.cloudflow.oa.mapper;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.oa.domain.vo.OaIdentityReference;
import com.cloudflow.oa.service.impl.OaRemoteReferenceService;
import com.cloudflow.oa.service.remote.OaHrQueryClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * OA 跨服务身份/部门/人事主数据查询适配器（已解耦跨库直查 sys_* 与 hr_* 表）。
 */
@Component
@RequiredArgsConstructor
public class OaIdentityReferenceMapper {

    private final OaRemoteReferenceService remoteReferenceService;
    private final OaHrQueryClient hrQueryClient;

    public boolean mayInviteRfq(Long actorId, Long ownerId, Long tenantId) {
        if (actorId == null) {
            return false;
        }
        List<OaRemoteModels.UserOptionVO> admins = remoteReferenceService.listUsersByRoles(
                tenantId, List.of("admin"), null, actorId);
        if (!admins.isEmpty()) {
            return true;
        }
        if (Objects.equals(actorId, ownerId)) {
            return remoteReferenceService.hasPermission(tenantId, actorId, "oa:rfq:invite", false, false);
        }
        return false;
    }

    public OaIdentityReference user(Long id, Long tenantId) {
        if (id == null) {
            return null;
        }
        List<OaRemoteModels.UserOptionVO> list = remoteReferenceService.listUsersByIds(tenantId, List.of(id), false);
        return list.isEmpty() ? null : toUserRef(list.get(0), tenantId);
    }

    public List<OaIdentityReference> users(List<Long> ids, Long tenantId) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        List<OaRemoteModels.UserOptionVO> list = remoteReferenceService.listUsersByIds(tenantId, ids, false);
        return list.stream().map(item -> toUserRef(item, tenantId)).toList();
    }

    public OaIdentityReference userForUpdate(Long id, Long tenantId) {
        if (id == null) {
            return null;
        }
        List<OaRemoteModels.UserOptionVO> list = remoteReferenceService.listUsersByIds(tenantId, List.of(id), true);
        return list.isEmpty() ? null : toUserRef(list.get(0), tenantId);
    }

    public String applicantPositionLevel(Long userId, Long tenantId) {
        if (userId == null) {
            return null;
        }
        R<List<String>> res = hrQueryClient.applicantPositionLevels(tenantId, userId);
        if (res == null || !res.isSuccess() || res.getData() == null || res.getData().isEmpty()) {
            return null;
        }
        return res.getData().get(0);
    }

    public List<OaIdentityReference> employeesForUser(Long userId, Long tenantId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        R<List<OaRemoteModels.EmployeeRefVO>> res = hrQueryClient.activeEmployees(tenantId, userId, null);
        return toEmployeeRefs(res);
    }

    public OaIdentityReference employee(Long id, Long tenantId) {
        if (id == null) {
            return null;
        }
        R<List<OaRemoteModels.EmployeeRefVO>> res = hrQueryClient.activeEmployees(tenantId, null, id);
        List<OaIdentityReference> refs = toEmployeeRefs(res);
        return refs.isEmpty() ? null : refs.get(0);
    }

    public OaIdentityReference employeeRecord(Long id, Long tenantId) {
        if (id == null) {
            return null;
        }
        R<OaRemoteModels.EmployeeRefVO> res = hrQueryClient.employeeRecord(id, tenantId);
        if (res == null || !res.isSuccess() || res.getData() == null) {
            return null;
        }
        return toEmployeeRef(res.getData());
    }

    public long employeeLinkCount(Long userId, Long tenantId) {
        if (userId == null) {
            return 0L;
        }
        if (remoteReferenceService.listUsersByIds(tenantId, List.of(userId), true).isEmpty()) {
            return 0L;
        }
        R<Long> res = hrQueryClient.employeeLinkCount(tenantId, userId);
        return res != null && res.isSuccess() && res.getData() != null ? res.getData() : 0L;
    }

    public OaIdentityReference jobLevel(Long id, Long tenantId) {
        if (id == null) {
            return null;
        }
        R<List<OaRemoteModels.JobLevelRefVO>> res = hrQueryClient.jobLevels(tenantId, id);
        List<OaIdentityReference> refs = toJobLevelRefs(res);
        return refs.isEmpty() ? null : refs.get(0);
    }

    public List<OaIdentityReference> employees(Long tenantId) {
        R<List<OaRemoteModels.EmployeeRefVO>> res = hrQueryClient.activeEmployees(tenantId, null, null);
        return toEmployeeRefs(res);
    }

    public List<OaIdentityReference> jobLevels(Long tenantId) {
        R<List<OaRemoteModels.JobLevelRefVO>> res = hrQueryClient.jobLevels(tenantId, null);
        return toJobLevelRefs(res);
    }

    public OaIdentityReference department(Long id, Long tenantId) {
        if (id == null) {
            return null;
        }
        List<OaRemoteModels.DeptDetailVO> list = remoteReferenceService.listDepts(tenantId, true, id, null);
        if (list.isEmpty()) {
            return null;
        }
        OaRemoteModels.DeptDetailVO dept = list.get(0);
        OaIdentityReference ref = new OaIdentityReference();
        ref.setId(dept.getDeptId());
        ref.setTenantId(tenantId);
        ref.setName(dept.getDeptName());
        ref.setDeptId(dept.getDeptId());
        ref.setDeptName(dept.getDeptName());
        ref.setParentId(dept.getParentId());
        ref.setLeaderUserId(dept.getLeaderUserId());
        return ref;
    }

    private OaIdentityReference toUserRef(OaRemoteModels.UserOptionVO user, Long tenantId) {
        OaIdentityReference ref = new OaIdentityReference();
        ref.setId(user.getUserId());
        ref.setTenantId(tenantId);
        ref.setName(OaRemoteReferenceService.displayName(user));
        ref.setUserId(user.getUserId());
        ref.setDeptId(user.getDeptId());
        ref.setDeptName(user.getDeptName());
        return ref;
    }

    private List<OaIdentityReference> toEmployeeRefs(R<List<OaRemoteModels.EmployeeRefVO>> res) {
        if (res == null || !res.isSuccess() || res.getData() == null) {
            return Collections.emptyList();
        }
        return res.getData().stream().map(this::toEmployeeRef).toList();
    }

    private OaIdentityReference toEmployeeRef(OaRemoteModels.EmployeeRefVO row) {
        OaIdentityReference ref = new OaIdentityReference();
        ref.setId(row.getId());
        ref.setTenantId(row.getTenantId());
        ref.setName(row.getName());
        ref.setUserId(row.getUserId());
        ref.setDeptId(row.getDeptId());
        ref.setJobLevelId(row.getJobLevelId());
        return ref;
    }

    private List<OaIdentityReference> toJobLevelRefs(R<List<OaRemoteModels.JobLevelRefVO>> res) {
        if (res == null || !res.isSuccess() || res.getData() == null) {
            return Collections.emptyList();
        }
        return res.getData().stream().map(row -> {
            OaIdentityReference ref = new OaIdentityReference();
            ref.setId(row.getId());
            ref.setTenantId(row.getTenantId());
            ref.setName(row.getName());
            return ref;
        }).toList();
    }
}
