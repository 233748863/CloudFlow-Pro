package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.domain.dto.ResetPasswordDTO;
import com.cloudflow.auth.domain.dto.SysUserQueryDTO;
import com.cloudflow.auth.domain.dto.SysUserSaveDTO;
import com.cloudflow.auth.domain.vo.SysUserOptionVO;
import com.cloudflow.auth.domain.vo.SysUserSensitiveVO;
import com.cloudflow.auth.domain.vo.SysUserVO;
import com.cloudflow.auth.service.ISysUserService;
import com.cloudflow.auth.service.PasswordPolicyService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping({"/system/users", "/system/user"})
@RequiredArgsConstructor
public class SysUserController {

    private final ISysUserService sysUserService;
    private final PasswordPolicyService passwordPolicyService;

    @GetMapping("/options")
    @SaCheckLogin
    @SaCheckPermission("system:lookup:read")
    public R<PageResult<SysUserOptionVO>> options(PageQuery page) {
        return R.ok(sysUserService.selectUserOptions(page));
    }

    @GetMapping({"", "/list"})
    @SaCheckPermission("system:user:list")
    public R<PageResult<SysUserVO>> list(SysUserQueryDTO query, PageQuery pageQuery) {
        return R.ok(sysUserService.selectUserPage(query, pageQuery));
    }

    @GetMapping("/{userId}")
    @SaCheckPermission("system:user:query")
    public R<SysUserVO> getInfo(@PathVariable("userId") Long userId) {
        return R.ok(sysUserService.selectUserDetailVO(userId));
    }

    @GetMapping("/{userId}/sensitive")
    @SaCheckPermission("system:user:query")
    public R<SysUserSensitiveVO> getSensitive(@PathVariable("userId") Long userId) {
        return R.ok(sysUserService.selectUserSensitive(userId));
    }

    @PostMapping
    @RepeatSubmit
    @SaCheckPermission("system:user:add")
    public R<Integer> add(@Valid @RequestBody SysUserSaveDTO dto) {
        try {
            SysUser user = toEntity(dto);
            user.setPwdResetRequired("1");
            return R.ok(sysUserService.insertUser(user, dto.getRoleIds(), dto.getPostIds()));
        } catch (IllegalStateException ex) {
            return R.fail(ex.getMessage());
        }
    }

    @PutMapping
    @RepeatSubmit
    @SaCheckPermission("system:user:edit")
    public R<Integer> edit(@Valid @RequestBody SysUserSaveDTO dto) {
        return R.ok(sysUserService.updateUser(toEntity(dto), dto.getRoleIds(), dto.getPostIds()));
    }

    @PutMapping("/{userId}/password")
    @RepeatSubmit
    @SaCheckPermission("system:user:edit")
    public R<Integer> resetPassword(@PathVariable("userId") Long userId, @RequestBody ResetPasswordDTO dto) {
        String password = dto.getPassword() == null ? "" : dto.getPassword().trim();
        if (!StringUtils.hasText(password)) {
            return R.fail("密码不能为空");
        }
        SysUser target = sysUserService.selectUserById(userId);
        if (target == null) {
            return R.fail("用户不存在");
        }
        passwordPolicyService.validateOrThrow(password, target);
        return R.ok(sysUserService.resetPwd(userId, password));
    }

    @DeleteMapping("/{userIds}")
    @SaCheckPermission("system:user:remove")
    public R<Integer> remove(@PathVariable("userIds") Long[] userIds) {
        return R.ok(sysUserService.deleteUserByIds(userIds));
    }

    @PostMapping("/batch")
    @SaCheckPermission("system:user:query")
    public R<List<SysUserVO>> batchGetUsers(@RequestBody List<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return R.ok(Collections.emptyList());
        }
        return R.ok(sysUserService.selectUserVOByIds(userIds));
    }

    private SysUser toEntity(SysUserSaveDTO dto) {
        SysUser user = new SysUser();
        user.setUserId(dto.getUserId());
        user.setDeptId(dto.getDeptId());
        user.setUserName(dto.getUserName());
        user.setNickName(dto.getNickName());
        user.setEmail(dto.getEmail());
        user.setPhonenumber(dto.getPhonenumber());
        user.setSex(dto.getSex());
        user.setPassword(dto.getPassword());
        user.setStatus(dto.getStatus());
        user.setVersion(dto.getVersion());
        user.setRemark(dto.getRemark());
        return user;
    }
}
