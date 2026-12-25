package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.redis.core.SysConfigHelper;
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.cloudflow.oa.domain.vo.DirectoryDeptVO;
import com.cloudflow.oa.domain.vo.DirectoryEmployeeVO;
import com.cloudflow.oa.mapper.ContactMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 企业员工通讯录 Controller（强类型 VO + 唯一 PageResult 分页）。
 */
@RestController
@RequestMapping("/contact")
@RequiredArgsConstructor
public class ContactController {

    private static final int DEFAULT_MAX_PAGE_SIZE = 100;

    private final ContactMapper contactMapper;
    private final SysConfigHelper sysConfigHelper;

    @GetMapping("/list")
    @SaCheckPermission("oa:contact:list")
    public R<PageResult<DirectoryEmployeeVO>> list(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "deptId", required = false) Long deptId,
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "20") Integer pageSize) {
        int current = normalizePageNum(pageNum);
        int size = normalizePageSize(pageSize);
        String normalizedKeyword = StringUtils.hasText(keyword) ? keyword.trim() : null;
        int total = contactMapper.countContacts(normalizedKeyword, deptId);
        List<DirectoryEmployeeVO> records = contactMapper.selectContacts(
                normalizedKeyword,
                deptId,
                (current - 1) * size,
                size);
        records.forEach(this::maskEmployee);
        return R.ok(PageResult.of(records, total, current, size));
    }

    @GetMapping("/dept/tree")
    @SaCheckPermission("oa:contact:list")
    public R<List<DirectoryDeptVO>> deptTree() {
        List<DirectoryDeptVO> depts = contactMapper.selectDeptTree();
        depts.forEach(this::maskDept);
        return R.ok(depts);
    }

    @GetMapping("/user/{userId}")
    @SaCheckPermission("oa:contact:list")
    public R<DirectoryEmployeeVO> getUserDetail(@PathVariable("userId") Long userId) {
        DirectoryEmployeeVO user = contactMapper.selectUserDetail(userId);
        if (user == null) {
            return R.fail("用户不存在");
        }
        maskEmployee(user);
        return R.ok(user);
    }

    private void maskEmployee(DirectoryEmployeeVO employee) {
        if (employee == null) {
            return;
        }
        if (StringUtils.hasText(employee.getPhonenumber())) {
            employee.setPhonenumber(SensitiveUtils.maskPhone(employee.getPhonenumber()));
        }
        if (StringUtils.hasText(employee.getEmail())) {
            employee.setEmail(SensitiveUtils.maskEmail(employee.getEmail()));
        }
    }

    private void maskDept(DirectoryDeptVO dept) {
        if (dept == null) {
            return;
        }
        if (StringUtils.hasText(dept.getPhone())) {
            dept.setPhone(SensitiveUtils.maskPhone(dept.getPhone()));
        }
        if (StringUtils.hasText(dept.getEmail())) {
            dept.setEmail(SensitiveUtils.maskEmail(dept.getEmail()));
        }
    }

    private int normalizePageNum(Integer pageNum) {
        return pageNum == null || pageNum < 1 ? 1 : pageNum;
    }

    private int normalizePageSize(Integer pageSize) {
        int max = sysConfigHelper.getConfigInt("sys.oa.contact.maxPageSize", DEFAULT_MAX_PAGE_SIZE);
        if (pageSize == null || pageSize < 1) {
            return 20;
        }
        return Math.min(pageSize, Math.min(max, 100));
    }
}
