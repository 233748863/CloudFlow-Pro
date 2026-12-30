package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.SysDept;
import com.cloudflow.auth.domain.dto.DeptMigrateRequest;
import com.cloudflow.auth.domain.dto.SysDeptSaveDTO;
import com.cloudflow.auth.domain.vo.SysDeptTreeVO;
import com.cloudflow.auth.service.SysDeptAdminService;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping({"/system/depts", "/system/dept"})
@RequiredArgsConstructor
public class SysDeptController {

    private final SysDeptAdminService sysDeptAdminService;

    @GetMapping("/tree")
    @SaCheckPermission("system:dept:list")
    public R<List<SysDeptTreeVO>> getDeptTree() {
        return R.ok(sysDeptAdminService.getDeptTreeWithStats());
    }

    @GetMapping("/{deptId}")
    @SaCheckPermission("system:dept:query")
    public R<SysDeptTreeVO> getById(@PathVariable("deptId") Long deptId) {
        return R.ok(sysDeptAdminService.getDeptDetailVO(deptId));
    }

    @PostMapping
    @RepeatSubmit
    @SysLog("新增部门")
    @SaCheckPermission("system:dept:add")
    public R<Boolean> add(@Valid @RequestBody SysDeptSaveDTO dto) {
        return R.ok(sysDeptAdminService.addDept(toEntity(dto)));
    }

    @PutMapping
    @RepeatSubmit
    @SysLog("修改部门")
    @SaCheckPermission("system:dept:edit")
    public R<Boolean> edit(@Valid @RequestBody SysDeptSaveDTO dto) {
        boolean leaderSpecified = Boolean.TRUE.equals(dto.getLeaderUserIdSpecified()) || dto.getLeaderUserId() != null;
        boolean calendarSpecified = Boolean.TRUE.equals(dto.getHolidayCalendarIdSpecified()) || dto.getHolidayCalendarId() != null;
        return R.ok(sysDeptAdminService.updateDept(toEntity(dto), leaderSpecified, calendarSpecified));
    }

    @PostMapping("/migrate")
    @RepeatSubmit
    @SaCheckPermission("system:dept:edit")
    public R<Integer> migrate(@RequestBody DeptMigrateRequest request) {
        return R.ok(sysDeptAdminService.migrateUsers(request.getSourceDeptId(), request.getTargetDeptId()));
    }

    @DeleteMapping("/{deptId}")
    @SaCheckPermission("system:dept:remove")
    public R<Boolean> remove(@PathVariable("deptId") Long deptId) {
        return R.ok(sysDeptAdminService.removeDept(deptId));
    }

    private SysDept toEntity(SysDeptSaveDTO dto) {
        SysDept dept = new SysDept();
        dept.setDeptId(dto.getDeptId());
        dept.setParentId(dto.getParentId());
        dept.setDeptName(dto.getDeptName());
        dept.setOrderNum(dto.getOrderNum());
        if (Boolean.TRUE.equals(dto.getLeaderUserIdSpecified()) || dto.getLeaderUserId() != null) {
            dept.setLeaderUserId(dto.getLeaderUserId());
        }
        dept.setPhone(dto.getPhone());
        dept.setEmail(dto.getEmail());
        if (Boolean.TRUE.equals(dto.getHolidayCalendarIdSpecified()) || dto.getHolidayCalendarId() != null) {
            dept.setHolidayCalendarId(dto.getHolidayCalendarId());
        }
        dept.setStatus(dto.getStatus());
        dept.setVersion(dto.getVersion());
        return dept;
    }
}
