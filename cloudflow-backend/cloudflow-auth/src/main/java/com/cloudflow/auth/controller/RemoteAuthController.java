package com.cloudflow.auth.controller;

import com.cloudflow.auth.domain.SysDept;
import com.cloudflow.auth.domain.SysPost;
import com.cloudflow.auth.domain.SysTenant;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.domain.dto.HrUserProfileSyncDTO;
import com.cloudflow.auth.domain.dto.HrUserProvisionDTO;
import com.cloudflow.auth.domain.dto.SysUserSaveDTO;
import com.cloudflow.auth.domain.vo.SysDeptTreeVO;
import com.cloudflow.auth.domain.vo.SysTenantStatusVO;
import com.cloudflow.auth.domain.vo.SysUserVO;
import com.cloudflow.auth.mapper.SysDeptMapper;
import com.cloudflow.auth.mapper.SysTenantMapper;
import com.cloudflow.auth.service.ForcePasswordChangeService;
import com.cloudflow.auth.service.ISysPostService;
import com.cloudflow.auth.service.ISysUserService;
import com.cloudflow.auth.service.SysDeptAdminService;
import com.cloudflow.auth.util.DeptTreeBuilder;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.tenant.TenantBroker;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Auth 对外提供的内部远程调用接口。
 * 仅供微服务间调用，避免 HR 和 workflow 直接绑定到 Auth 的后台管理接口与登录态。
 */
@RestController
@RequestMapping("/inner/auth")
@RequiredArgsConstructor
public class RemoteAuthController {

    private static final String HR_CALLERS = "${cloudflow.security.inner.auth.hr-callers:cloudflow-service-hr}";
    private static final String WORKFLOW_CALLERS = "${cloudflow.security.inner.auth.workflow-callers:cloudflow-service-workflow}";
    private static final String GATEWAY_CALLERS = "${cloudflow.security.inner.auth.gateway-callers:cloudflow-gateway}";

    private final SysDeptMapper sysDeptMapper;
    private final SysTenantMapper sysTenantMapper;
    private final ISysPostService sysPostService;
    private final ISysUserService sysUserService;
    private final ForcePasswordChangeService forcePasswordChangeService;
    private final SysDeptAdminService sysDeptAdminService;

    /**
     * 网关侧轻量级租户状态查询。
     *
     * 仅校验"是否停用"和"是否过期"两项硬性禁用条件，不做用户数上限等软性校验
     * （这些由登录流程兜底）。网关只用它做"已登录用户能否继续访问业务接口"的判断。
     *
     * 返回 {@code reason}：
     * - {@code OK}：可正常使用
     * - {@code NOT_FOUND}：租户不存在（运营误删/数据异常）
     * - {@code DISABLED}：sys_tenant.status='1' 已停用
     * - {@code EXPIRED}：expire_time < now() 已过期
     */
    @Inner(allowedServices = {GATEWAY_CALLERS})
    @GetMapping("/tenant/status/{tenantId}")
    public R<SysTenantStatusVO> getTenantStatus(@PathVariable Long tenantId) {
        SysTenant tenant = TenantBroker.applyWithoutTenant(ignored -> sysTenantMapper.selectById(tenantId));
        if (tenant == null) {
            return R.ok(SysTenantStatusVO.of(false, "NOT_FOUND"));
        }
        if (!"0".equals(tenant.getStatus())) {
            return R.ok(SysTenantStatusVO.of(false, "DISABLED"));
        }
        if (tenant.getExpireTime() != null && LocalDateTime.now().isAfter(tenant.getExpireTime())) {
            int graceDays = tenant.getGraceReadonlyDays() == null ? 7 : Math.max(0, tenant.getGraceReadonlyDays());
            if (graceDays > 0) {
                LocalDateTime graceUntil = tenant.getExpireTime().plusDays(graceDays);
                if (!LocalDateTime.now().isAfter(graceUntil)) {
                    return R.ok(SysTenantStatusVO.readOnly("EXPIRED_READONLY", graceUntil));
                }
            }
            return R.ok(SysTenantStatusVO.of(false, "EXPIRED"));
        }
        return R.ok(SysTenantStatusVO.of(true, "OK"));
    }

    @Inner(allowedServices = {HR_CALLERS})
    @GetMapping("/dept/tree")
    public R<List<SysDeptTreeVO>> getDeptTree(@RequestParam(value = "tenantId", required = false) Long tenantId) {
        List<SysDept> depts = sysDeptMapper.selectAllOrdered();
        return R.ok(DeptTreeBuilder.build(sysDeptAdminService.toDeptTreeVOs(depts)));
    }

    @Inner(allowedServices = {HR_CALLERS})
    @GetMapping("/dept/{deptId}")
    public R<SysDeptTreeVO> getDeptById(@PathVariable Long deptId) {
        SysDept dept = sysDeptMapper.selectById(deptId);
        if (dept == null) {
            return R.ok(null);
        }
        List<SysDeptTreeVO> vos = sysDeptAdminService.toDeptTreeVOs(List.of(dept));
        return R.ok(vos.isEmpty() ? null : vos.get(0));
    }

    @Inner(allowedServices = {HR_CALLERS})
    @PostMapping("/dept")
    public R<Long> createDept(@RequestBody SysDept dept) {
        if (dept.getParentId() != null && dept.getParentId() > 0) {
            SysDept parent = sysDeptMapper.selectById(dept.getParentId());
            if (parent != null) {
                dept.setAncestors(parent.getAncestors() + "," + dept.getParentId());
            }
        } else {
            dept.setAncestors("0");
            dept.setParentId(0L);
        }
        if (!StringUtils.hasText(dept.getStatus())) {
            dept.setStatus("0");
        }
        sysDeptAdminService.addDept(dept);
        return R.ok(dept.getDeptId());
    }

    @Inner(allowedServices = {HR_CALLERS})
    @GetMapping("/post/list")
    public R<List<SysPost>> getPostList(@RequestParam(value = "tenantId", required = false) Long tenantId) {
        List<SysPost> posts = sysPostService.selectAllOrdered();
        return R.ok(posts);
    }

    @Inner(allowedServices = {HR_CALLERS})
    @GetMapping("/post/{postId}")
    public R<SysPost> getPostById(@PathVariable Long postId) {
        return R.ok(sysPostService.getById(postId));
    }

    @Inner(allowedServices = {HR_CALLERS})
    @PostMapping("/post")
    public R<Long> createPost(@RequestBody SysPost post) {
        if (!sysPostService.checkPostCodeUnique(post)) {
            return R.fail("岗位编码已存在");
        }
        if (!StringUtils.hasText(post.getStatus())) {
            post.setStatus("0");
        }
        sysPostService.save(post);
        return R.ok(post.getPostId());
    }

    @Inner(allowedServices = {HR_CALLERS, WORKFLOW_CALLERS})
    @GetMapping("/user/{userId}")
    public R<SysUserVO> getUser(@PathVariable Long userId) {
        return R.ok(sysUserService.selectUserDetailVO(userId));
    }

    @Inner(allowedServices = {HR_CALLERS})
    @GetMapping("/user/by-username")
    public R<SysUserVO> getUserByUserName(@RequestParam String userName) {
        return R.ok(sysUserService.selectUserDetailVOByUserName(userName));
    }

    @Inner(allowedServices = {HR_CALLERS, WORKFLOW_CALLERS})
    @PostMapping("/user/batch")
    public R<List<SysUserVO>> batchGetUsers(@RequestBody List<Long> userIds) {
        return R.ok(sysUserService.selectUserVOByIds(userIds));
    }

    @Inner(allowedServices = {HR_CALLERS})
    @PostMapping("/user")
    public R<Long> createUser(@RequestBody SysUserSaveDTO dto) {
        SysUser user = new SysUser();
        user.setDeptId(dto.getDeptId());
        user.setUserName(dto.getUserName());
        user.setNickName(dto.getNickName());
        user.setEmail(dto.getEmail());
        user.setPhonenumber(dto.getPhonenumber());
        user.setSex(dto.getSex());
        user.setPassword(dto.getPassword());
        user.setStatus(StringUtils.hasText(dto.getStatus()) ? dto.getStatus() : "0");
        user.setRemark(dto.getRemark());
        user.setPwdResetRequired(ForcePasswordChangeService.REQUIRED);
        sysUserService.insertUser(user, dto.getRoleIds(), dto.getPostIds());
        return R.ok(user.getUserId());
    }

    @Inner(allowedServices = {HR_CALLERS})
    @PostMapping("/users/provision-from-hr")
    public R<Long> provisionUserFromHr(@RequestBody HrUserProvisionDTO dto) {
        if (dto == null || !StringUtils.hasText(dto.getUserName())) {
            return R.fail("用户名不能为空");
        }
        String normalizedUserName = dto.getUserName().trim();
        SysUser existing = sysUserService.selectUserByUserName(normalizedUserName);
        if (existing != null && existing.getUserId() != null) {
            return R.ok(existing.getUserId());
        }
        SysUser user = new SysUser();
        user.setTenantId(dto.getTenantId());
        user.setDeptId(dto.getDeptId());
        user.setUserName(normalizedUserName);
        user.setNickName(StringUtils.hasText(dto.getNickName()) ? dto.getNickName().trim() : normalizedUserName);
        user.setEmail(dto.getEmail());
        user.setPhonenumber(dto.getPhonenumber());
        user.setSex(StringUtils.hasText(dto.getSex()) ? dto.getSex() : "2");
        user.setPassword(dto.getPassword());
        user.setStatus(StringUtils.hasText(dto.getStatus()) ? dto.getStatus() : "0");
        user.setRemark(dto.getRemark());
        Long[] postIds = dto.getPostIds() != null && !dto.getPostIds().isEmpty()
                ? dto.getPostIds().toArray(new Long[0]) : null;
        Long[] roleIds = dto.getRoleIds() != null && !dto.getRoleIds().isEmpty()
                ? dto.getRoleIds().toArray(new Long[0]) : null;
        user.setPwdResetRequired(ForcePasswordChangeService.REQUIRED);
        sysUserService.insertUser(user, roleIds, postIds);
        return R.ok(user.getUserId());
    }

    @Inner(allowedServices = {HR_CALLERS})
    @PutMapping("/user/{userId}")
    public R<Void> updateUser(@PathVariable Long userId, @RequestBody SysUserSaveDTO request) {
        SysUser existing = sysUserService.selectUserById(userId);
        if (existing == null) {
            return R.fail("用户不存在");
        }

        if (Boolean.TRUE.equals(request.getForceDeptSync())) {
            existing.setDeptId(request.getDeptId());
        } else if (request.getDeptId() != null) {
            existing.setDeptId(request.getDeptId());
        }
        if (request.getNickName() != null) {
            existing.setNickName(request.getNickName());
        }
        if (request.getEmail() != null) {
            existing.setEmail(request.getEmail());
        }
        if (request.getPhonenumber() != null) {
            existing.setPhonenumber(request.getPhonenumber());
        }
        if (request.getSex() != null) {
            existing.setSex(request.getSex());
        }
        if (request.getStatus() != null) {
            existing.setStatus(request.getStatus());
        }
        if (StringUtils.hasText(request.getPassword())) {
            existing.setPassword(request.getPassword());
        } else {
            existing.setPassword(null);
        }

        sysUserService.updateUser(existing, request.getRoleIds(), request.getPostIds());
        return R.ok();
    }

    @Inner(allowedServices = {HR_CALLERS})
    @PutMapping("/users/{userId}/sync-profile")
    public R<Void> syncUserProfileFromHr(@PathVariable Long userId, @RequestBody HrUserProfileSyncDTO dto) {
        if (dto == null) {
            return R.ok();
        }
        SysUser existing = sysUserService.selectUserById(userId);
        if (existing == null) {
            return R.fail("用户不存在");
        }
        // 仅同步人事档案关联字段，清空已加密密码避免误触密码重编码或校验
        existing.setPassword(null);
        if (Boolean.TRUE.equals(dto.getForceDeptSync()) || dto.getDeptId() != null) {
            existing.setDeptId(dto.getDeptId());
        }
        if (StringUtils.hasText(dto.getNickName())) {
            existing.setNickName(dto.getNickName().trim());
        }
        if (dto.getEmail() != null) {
            existing.setEmail(dto.getEmail().trim());
        }
        if (dto.getPhonenumber() != null) {
            existing.setPhonenumber(dto.getPhonenumber().trim());
        }
        Long[] postIds = dto.getPostIds() != null ? dto.getPostIds().toArray(new Long[0]) : null;
        sysUserService.updateUser(existing, null, postIds);
        return R.ok();
    }

    @Inner(allowedServices = {HR_CALLERS})
    @DeleteMapping("/user/{userId}")
    public R<Void> disableUser(@PathVariable Long userId) {
        SysUser existing = sysUserService.selectUserById(userId);
        if (existing == null) {
            return R.fail("用户不存在");
        }

        // 读取到的是已编码密码；停用不属于密码修改，不能重新校验或编码该值。
        existing.setPassword(null);
        existing.setStatus("1");
        sysUserService.updateUser(existing);
        return R.ok();
    }

}
