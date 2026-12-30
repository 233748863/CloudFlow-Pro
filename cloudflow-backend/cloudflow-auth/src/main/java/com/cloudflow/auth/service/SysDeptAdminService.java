package com.cloudflow.auth.service;

import com.cloudflow.auth.domain.SysDept;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.domain.vo.SysDeptTreeVO;
import com.cloudflow.auth.mapper.SysDeptMapper;
import com.cloudflow.auth.mapper.SysUserMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.holiday.api.HolidayCalendarService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SysDeptAdminService {

    private final SysDeptMapper sysDeptMapper;
    private final SysUserMapper sysUserMapper;
    private final UserDataScopeService userDataScopeService;
    private final HolidayCalendarService holidayCalendarService;

    public List<SysDeptTreeVO> getDeptTreeWithStats() {
        Long tenantId = UserContext.getTenantId();
        List<SysDeptTreeVO> flat = sysDeptMapper.selectDeptTreeRows(tenantId);
        if (flat == null || flat.isEmpty()) {
            return List.of();
        }
        Map<Long, SysDeptTreeVO> byId = new LinkedHashMap<>();
        for (SysDeptTreeVO node : flat) {
            node.setChildren(new ArrayList<>());
            byId.put(node.getDeptId(), node);
        }
        List<SysDeptTreeVO> roots = new ArrayList<>();
        for (SysDeptTreeVO node : flat) {
            SysDeptTreeVO parent = node.getParentId() != null ? byId.get(node.getParentId()) : null;
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    public SysDeptTreeVO getDeptDetailVO(Long deptId) {
        Long tenantId = UserContext.getTenantId();
        List<SysDeptTreeVO> flat = sysDeptMapper.selectDeptTreeRows(tenantId);
        for (SysDeptTreeVO node : flat) {
            if (Objects.equals(node.getDeptId(), deptId)) {
                return node;
            }
        }
        return null;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean addDept(SysDept dept) {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null) {
            throw new ServiceException("缺少租户上下文，不能新增部门", ErrorCodeConstants.BAD_REQUEST);
        }
        if (dept.getParentId() != null && dept.getParentId() > 0L) {
            SysDept parent = sysDeptMapper.selectById(dept.getParentId());
            if (parent != null) {
                dept.setAncestors(parent.getAncestors() + "," + dept.getParentId());
            } else {
                dept.setAncestors("0");
            }
        } else {
            dept.setAncestors("0");
            dept.setParentId(0L);
        }
        if (dept.getStatus() == null) {
            dept.setStatus("0");
        }
        dept.setTenantId(tenantId);
        validateLeader(dept.getLeaderUserId(), tenantId);
        dept.setDeleted(0);
        dept.setVersion(0);
        if (dept.getHolidayCalendarId() != null) {
            holidayCalendarService.getDateType(dept.getHolidayCalendarId(), LocalDate.now());
        }
        if (sysDeptMapper.insert(dept) != 1) {
            throw new ServiceException("部门新增失败，请刷新后重试", ErrorCodeConstants.CONCURRENT_MODIFICATION);
        }
        userDataScopeService.refreshByDeptId(dept.getDeptId());
        holidayCalendarService.invalidateAssignments();
        return true;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean updateDept(SysDept dept) {
        return updateDept(dept, dept.getLeaderUserId() != null, dept.getHolidayCalendarId() != null);
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean updateDept(SysDept dept, boolean leaderUserIdSpecified, boolean holidayCalendarIdSpecified) {
        SysDept current = requireDept(dept.getDeptId());
        Long previousParentId = current.getParentId();
        if (dept.getParentId() != null && dept.getParentId() > 0L) {
            SysDept parent = sysDeptMapper.selectById(dept.getParentId());
            if (parent != null) {
                dept.setAncestors(parent.getAncestors() + "," + dept.getParentId());
            }
        } else {
            dept.setAncestors("0");
            dept.setParentId(0L);
        }
        dept.setTenantId(current.getTenantId());
        if (leaderUserIdSpecified) validateLeader(dept.getLeaderUserId(), current.getTenantId());
        if (dept.getVersion() == null) {
            dept.setVersion(current.getVersion());
        }
        if (dept.getHolidayCalendarId() != null
                && !Objects.equals(dept.getHolidayCalendarId(), current.getHolidayCalendarId())) {
            holidayCalendarService.getDateType(dept.getHolidayCalendarId(), LocalDate.now());
        }
        if (sysDeptMapper.updateDeptAdmin(
                dept,
                leaderUserIdSpecified && dept.getLeaderUserId() == null,
                holidayCalendarIdSpecified && dept.getHolidayCalendarId() == null) != 1) {
            throw new ServiceException("部门已被其他操作修改，请刷新后重试", ErrorCodeConstants.CONCURRENT_MODIFICATION);
        }
        List<Long> refreshIds = new ArrayList<>();
        if (dept.getDeptId() != null) refreshIds.add(dept.getDeptId());
        if (dept.getParentId() != null) refreshIds.add(dept.getParentId());
        if (previousParentId != null) refreshIds.add(previousParentId);
        userDataScopeService.refreshByDeptIds(refreshIds);
        holidayCalendarService.invalidateAssignments();
        return true;
    }

    @Audit(name = "部门迁移", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public int migrateUsers(Long sourceDeptId, Long targetDeptId) {
        if (sourceDeptId == null || targetDeptId == null) {
            throw new ServiceException("源部门和目标部门不能为空", ErrorCodeConstants.BAD_REQUEST);
        }
        if (Objects.equals(sourceDeptId, targetDeptId)) {
            throw new ServiceException("源部门和目标部门不能相同", ErrorCodeConstants.BAD_REQUEST);
        }

        SysDept source = requireDept(sourceDeptId);
        SysDept target = requireDept(targetDeptId);
        if (!Objects.equals(source.getTenantId(), target.getTenantId())) {
            throw new ServiceException("不允许跨租户迁移部门成员", ErrorCodeConstants.BAD_REQUEST);
        }

        List<SysUser> users = sysUserMapper.selectByDeptAndTenant(sourceDeptId, source.getTenantId());
        if (users.isEmpty()) {
            return 0;
        }

        for (SysUser user : users) {
            SysUser update = new SysUser();
            update.setUserId(user.getUserId());
            update.setDeptId(targetDeptId);
            sysUserMapper.updateById(update);
        }
        userDataScopeService.refreshByDeptIds(List.of(sourceDeptId, targetDeptId));
        return users.size();
    }

    public void assertDeptRemovable(Long deptId) {
        SysDept dept = requireDept(deptId);

        long childCount = sysDeptMapper.countChildren(deptId, dept.getTenantId());
        if (childCount > 0) {
            throw new ServiceException("存在子部门，不允许删除", ErrorCodeConstants.CONCURRENT_MODIFICATION);
        }

        long userCount = sysUserMapper.countByDeptAndTenant(deptId, dept.getTenantId());
        if (userCount > 0) {
            throw new ServiceException("部门下仍有 " + userCount + " 个用户，请先迁移", ErrorCodeConstants.CONCURRENT_MODIFICATION);
        }
    }

    @Audit(name = "删除部门", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public boolean removeDept(Long deptId) {
        assertDeptRemovable(deptId);
        boolean success = sysDeptMapper.deleteById(deptId) > 0;
        if (success) {
            userDataScopeService.refreshByDeptId(deptId);
            holidayCalendarService.invalidateAssignments();
        }
        return success;
    }

    private SysDept requireDept(Long deptId) {
        Long tenantId = UserContext.getTenantId();
        SysDept dept = sysDeptMapper.selectByDeptIdAndTenant(deptId, tenantId);
        if (dept == null) {
            throw new ServiceException("部门不存在: " + deptId, ErrorCodeConstants.BAD_REQUEST);
        }
        return dept;
    }

    public List<SysDeptTreeVO> toDeptTreeVOs(List<SysDept> departments) {
        if (departments == null || departments.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = departments.stream().map(SysDept::getLeaderUserId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, SysUser> users = userIds.isEmpty()
                ? Map.of()
                : sysUserMapper.selectBatchIds(userIds).stream()
                        .collect(Collectors.toMap(SysUser::getUserId, user -> user));
        List<SysDeptTreeVO> result = new ArrayList<>(departments.size());
        for (SysDept dept : departments) {
            SysDeptTreeVO vo = new SysDeptTreeVO();
            vo.setDeptId(dept.getDeptId());
            vo.setTenantId(dept.getTenantId());
            vo.setParentId(dept.getParentId());
            vo.setAncestors(dept.getAncestors());
            vo.setDeptName(dept.getDeptName());
            vo.setOrderNum(dept.getOrderNum());
            vo.setLeaderUserId(dept.getLeaderUserId());
            SysUser user = dept.getLeaderUserId() == null ? null : users.get(dept.getLeaderUserId());
            if (user != null && Objects.equals(user.getTenantId(), dept.getTenantId())) {
                vo.setLeaderName(user.getNickName());
            }
            vo.setPhone(dept.getPhone());
            vo.setEmail(dept.getEmail());
            vo.setHolidayCalendarId(dept.getHolidayCalendarId());
            vo.setStatus(dept.getStatus());
            vo.setVersion(dept.getVersion());
            vo.setChildren(new ArrayList<>());
            result.add(vo);
        }
        return result;
    }

    private void validateLeader(Long userId, Long tenantId) {
        if (userId == null) return;
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null || !Objects.equals(user.getTenantId(), tenantId)
                || !"0".equals(user.getStatus()) || !Integer.valueOf(0).equals(user.getDeleted())) {
            throw new ServiceException("请选择本租户的有效部门负责人", ErrorCodeConstants.BAD_REQUEST);
        }
    }
}
