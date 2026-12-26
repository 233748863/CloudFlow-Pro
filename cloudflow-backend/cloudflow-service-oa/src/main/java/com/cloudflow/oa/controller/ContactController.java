package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.audit.domain.SysAuditLogEntity;
import com.cloudflow.common.audit.mapper.SysAuditLogMapper;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.redis.core.SysConfigHelper;
import com.cloudflow.common.sensitive.context.SensitiveContext;
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.cloudflow.oa.domain.vo.DirectoryDeptVO;
import com.cloudflow.oa.domain.vo.DirectoryEmployeeSensitiveVO;
import com.cloudflow.oa.domain.vo.DirectoryEmployeeVO;
import com.cloudflow.oa.mapper.ContactMapper;
import com.cloudflow.oa.service.remote.OaHrQueryClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 企业员工通讯录 Controller（强类型 VO + 唯一 PageResult 分页 + HR 真实工号关联 + 受控解敏审计）。
 */
@Slf4j
@RestController
@RequestMapping("/contact")
@RequiredArgsConstructor
public class ContactController {

    private static final int DEFAULT_MAX_PAGE_SIZE = 100;
    private static final Set<String> UNMASK_ROLES = Set.of(
        "admin", "super_admin", "hr_admin", "hr_manager", "hr_specialist"
    );
    private static final String PERM_CONTACT_UNMASK = "oa:contact:unmask";

    private final ContactMapper contactMapper;
    private final SysConfigHelper sysConfigHelper;
    private final OaHrQueryClient hrQueryClient;
    private final SysAuditLogMapper auditLogMapper;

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
        Map<Long, String> empNoMap = loadEmployeeNoMap(null);
        for (DirectoryEmployeeVO employee : records) {
            enrichEmployeeMeta(employee, empNoMap);
            maskEmployee(employee);
        }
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
        enrichEmployeeMeta(user, loadEmployeeNoMap(userId));
        maskEmployee(user);
        return R.ok(user);
    }

    @GetMapping("/user/{userId}/sensitive")
    @SaCheckPermission("oa:contact:list")
    public R<DirectoryEmployeeSensitiveVO> getUserSensitive(@PathVariable("userId") Long userId) {
        if (!canRevealContact(userId)) {
            writeContactAudit("查看通讯录联系方式明文(拒绝)", "OA_CONTACT:" + userId, "原因=角色或权限不足");
            throw new ServiceException("无权查看员工联系方式明文", ErrorCodeConstants.FORBIDDEN);
        }
        DirectoryEmployeeVO user = contactMapper.selectUserDetailPlaintext(userId);
        if (user == null) {
            throw new ServiceException("用户不存在", ErrorCodeConstants.NOT_FOUND);
        }
        writeContactAudit("查看通讯录联系方式明文", "OA_CONTACT:" + userId, "字段=phonenumber,email");
        SensitiveContext.allowPlaintextForCurrentRequest();

        DirectoryEmployeeSensitiveVO vo = new DirectoryEmployeeSensitiveVO();
        vo.setUserId(user.getUserId());
        vo.setPhonenumber(user.getPhonenumber());
        vo.setEmail(user.getEmail());
        return R.ok(vo);
    }

    private void enrichEmployeeMeta(DirectoryEmployeeVO employee, Map<Long, String> empNoMap) {
        if (employee == null) {
            return;
        }
        if (employee.getUserId() != null) {
            employee.setEmployeeNo(empNoMap.get(employee.getUserId()));
            employee.setCanViewPlaintext(canRevealContact(employee.getUserId()));
        } else {
            employee.setCanViewPlaintext(false);
        }
    }

    private Map<Long, String> loadEmployeeNoMap(Long userId) {
        try {
            Long tenantId = UserContext.getTenantId();
            if (tenantId == null) {
                return Collections.emptyMap();
            }
            R<List<OaRemoteModels.EmployeeRefVO>> res = hrQueryClient.activeEmployees(tenantId, userId, null);
            if (res == null || !res.isSuccess() || res.getData() == null) {
                return Collections.emptyMap();
            }
            Map<Long, String> result = new HashMap<>();
            for (OaRemoteModels.EmployeeRefVO emp : res.getData()) {
                if (emp != null && emp.getUserId() != null && StringUtils.hasText(emp.getEmployeeNo())) {
                    result.putIfAbsent(emp.getUserId(), emp.getEmployeeNo().trim());
                }
            }
            return result;
        } catch (Exception ex) {
            log.warn("批量获取通讯录员工工号失败，降级忽略: error={}", ex.getMessage());
            return Collections.emptyMap();
        }
    }

    private boolean canRevealContact(Long targetUserId) {
        Long currentUserId = UserContext.getUserId();
        if (currentUserId != null && Objects.equals(currentUserId, targetUserId)) {
            return true;
        }
        Set<String> permissions = UserContext.getPermissions();
        if (permissions != null
                && (permissions.contains("*:*:*")
                    || permissions.contains("*:*")
                    || permissions.contains("*")
                    || permissions.contains(PERM_CONTACT_UNMASK))) {
            return true;
        }
        Set<String> roles = UserContext.getRoles();
        if (roles != null) {
            for (String role : roles) {
                if (StringUtils.hasText(role) && UNMASK_ROLES.contains(role.trim().toLowerCase(Locale.ROOT))) {
                    return true;
                }
            }
        }
        return false;
    }

    private void writeContactAudit(String action, String businessId, String detail) {
        try {
            SysAuditLogEntity entry = new SysAuditLogEntity();
            entry.setTenantId(UserContext.getTenantId());
            entry.setBizModule("oa");
            entry.setAuditName(action);
            entry.setAuditField(businessId);
            entry.setAfterVal(detail);
            entry.setHighRisk(1);
            entry.setRiskLevel("HIGH");
            entry.setCreateBy(StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system");
            entry.setCreateTime(LocalDateTime.now());
            auditLogMapper.insert(entry);
        } catch (Exception ex) {
            log.warn("写入通讯录明文查看审计日志失败: target={}, error={}", businessId, ex.getMessage());
        }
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
