package com.cloudflow.auth.controller.inner;

import com.cloudflow.auth.domain.dto.crm.InnerCrmFileBindDTO;
import com.cloudflow.auth.domain.dto.crm.InnerCrmFileQueryDTO;
import com.cloudflow.auth.domain.dto.crm.InnerCrmPrivateFileCreateDTO;
import com.cloudflow.auth.domain.dto.crm.InnerCrmPrivateFileInsertParam;
import com.cloudflow.auth.domain.vo.crm.InnerCrmDeptVO;
import com.cloudflow.auth.domain.vo.crm.InnerCrmDictItemVO;
import com.cloudflow.auth.domain.vo.crm.InnerCrmFileVO;
import com.cloudflow.auth.domain.vo.crm.InnerCrmPortalIdentityVO;
import com.cloudflow.auth.domain.vo.crm.InnerCrmRoleVO;
import com.cloudflow.auth.domain.vo.crm.InnerCrmUserVO;
import com.cloudflow.auth.mapper.InnerCrmSupportMapper;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.tenant.TenantContext;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 供 cloudflow-service-crm 调用的纯内部支撑接口（解耦 CRM 跨库直查/直改 sys_* 表）。
 */
@Slf4j
@RestController
@RequestMapping("/inner/auth/crm")
@RequiredArgsConstructor
public class InnerCrmSupportController {

    private static final String DEFAULT_STORAGE_TYPE = "LOCAL";
    private static final String DEFAULT_PRIVATE_FILE_TYPE = "CRM_EMAIL_ATTACHMENT";
    private static final String ACCESS_PRIVATE = "PRIVATE";

    private final InnerCrmSupportMapper innerCrmSupportMapper;

    @GetMapping("/users/{userId}/permissions")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<String>> getUserPermissions(@PathVariable("userId") Long userId) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (userId == null) {
            return R.ok(Collections.emptyList());
        }
        List<String> permissions = innerCrmSupportMapper.selectUserPermissions(tenantId, userId);
        return R.ok(permissions != null ? permissions : Collections.emptyList());
    }

    @GetMapping("/users/{userId}/info")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<InnerCrmUserVO> getUserInfo(@PathVariable("userId") Long userId) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (userId == null) {
            return R.ok(null);
        }
        InnerCrmUserVO userInfo = innerCrmSupportMapper.selectUserInfo(tenantId, userId);
        return R.ok(userInfo);
    }

    @PostMapping("/users/active-ids")
    @Inner(allowedServices = "cloudflow-service-crm")
    @RepeatSubmit.Disabled
    public R<List<Long>> getActiveUserIds(@RequestBody(required = false) List<Long> userIds) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        List<Long> sanitizedIds = sanitizeIds(userIds);
        if (sanitizedIds.isEmpty()) {
            return R.ok(Collections.emptyList());
        }
        List<Long> activeIds = innerCrmSupportMapper.selectActiveUserIds(tenantId, sanitizedIds);
        return R.ok(activeIds != null ? activeIds : Collections.emptyList());
    }

    @GetMapping("/users/by-permission")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<Long>> getUsersByPermission(@RequestParam("permCode") String permCode) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (!StringUtils.hasText(permCode)) {
            return R.ok(Collections.emptyList());
        }
        List<Long> userIds = innerCrmSupportMapper.selectActiveUserIdsByPermission(tenantId, permCode.trim());
        return R.ok(userIds != null ? userIds : Collections.emptyList());
    }

    @GetMapping("/users/{userId}/roles")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmRoleVO>> getUserRoles(@PathVariable("userId") Long userId) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (userId == null) {
            return R.ok(Collections.emptyList());
        }
        List<InnerCrmRoleVO> roles = innerCrmSupportMapper.selectUserRoles(tenantId, userId);
        return R.ok(roles != null ? roles : Collections.emptyList());
    }

    @GetMapping("/depts/{deptId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<InnerCrmDeptVO> getDeptById(@PathVariable("deptId") Long deptId) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (deptId == null) {
            return R.ok(null);
        }
        InnerCrmDeptVO dept = innerCrmSupportMapper.selectDeptById(tenantId, deptId);
        return R.ok(dept);
    }

    @GetMapping("/depts/tree")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmDeptVO>> getDeptTree() {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        List<InnerCrmDeptVO> depts = innerCrmSupportMapper.selectDeptTree(tenantId);
        return R.ok(depts != null ? depts : Collections.emptyList());
    }

    @GetMapping("/config")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<String> getConfigValue(@RequestParam("key") String key) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (!StringUtils.hasText(key)) {
            return R.ok(null);
        }
        String value = innerCrmSupportMapper.selectConfigValue(tenantId, key.trim());
        return R.ok(value);
    }

    @GetMapping("/dicts/{dictType}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmDictItemVO>> getDictItems(@PathVariable("dictType") String dictType) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (!StringUtils.hasText(dictType)) {
            return R.ok(Collections.emptyList());
        }
        List<InnerCrmDictItemVO> items = innerCrmSupportMapper.selectDictItems(tenantId, dictType.trim());
        return R.ok(items != null ? items : Collections.emptyList());
    }

    @GetMapping("/portal-users/{portalUserId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<InnerCrmPortalIdentityVO> getPortalIdentity(@PathVariable("portalUserId") Long portalUserId) {
        if (portalUserId == null) {
            return R.ok(null);
        }
        Long tenantId = resolveTenantId();
        InnerCrmPortalIdentityVO identity = innerCrmSupportMapper.selectPortalIdentity(tenantId, portalUserId);
        return R.ok(identity);
    }

    @GetMapping("/tenants/{tenantId}/active")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<Boolean> isTenantActive(@PathVariable("tenantId") Long tenantId) {
        if (tenantId == null) {
            return R.ok(Boolean.FALSE);
        }
        Integer activeCount = innerCrmSupportMapper.countActiveTenant(tenantId);
        return R.ok(activeCount != null && activeCount > 0);
    }

    @PostMapping("/files/query")
    @Inner(allowedServices = "cloudflow-service-crm")
    @RepeatSubmit.Disabled
    public R<List<InnerCrmFileVO>> queryFiles(@RequestBody(required = false) InnerCrmFileQueryDTO query) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (query == null) {
            return R.ok(Collections.emptyList());
        }
        List<Long> sanitizedFileIds = sanitizeIds(query.getFileIds());
        boolean hasBizType = StringUtils.hasText(query.getBizType());
        boolean hasBizId = StringUtils.hasText(query.getBizId());
        boolean hasFileIds = !sanitizedFileIds.isEmpty();
        if (!hasBizType && !hasBizId && !hasFileIds) {
            return R.ok(Collections.emptyList());
        }
        List<InnerCrmFileVO> files = innerCrmSupportMapper.selectFiles(
                tenantId,
                hasBizType ? query.getBizType().trim() : null,
                hasBizId ? query.getBizId().trim() : null,
                hasFileIds ? sanitizedFileIds : null,
                StringUtils.hasText(query.getAccessType()) ? query.getAccessType().trim() : null,
                StringUtils.hasText(query.getCreateBy()) ? query.getCreateBy().trim() : null,
                query.getPortalOwnerId(),
                query.getRequireNoPortalOwner(),
                query.getRequirePortalOwner());
        return R.ok(files != null ? files : Collections.emptyList());
    }

    @GetMapping("/files/{fileId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<InnerCrmFileVO> getFileById(@PathVariable("fileId") Long fileId) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (fileId == null) {
            return R.ok(null);
        }
        InnerCrmFileVO file = innerCrmSupportMapper.selectFileById(tenantId, fileId);
        return R.ok(file);
    }

    @PostMapping("/files/bind")
    @Inner(allowedServices = "cloudflow-service-crm")
    @RepeatSubmit
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> bindFiles(@Valid @RequestBody InnerCrmFileBindDTO request) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        List<Long> sanitizedFileIds = sanitizeIds(request.getFileIds());
        if (sanitizedFileIds.isEmpty()) {
            return R.ok(0);
        }
        String bizType = request.getBizType().trim();
        String bizId = request.getBizId().trim();
        String expectedBizType = StringUtils.hasText(request.getExpectedBizType())
                ? request.getExpectedBizType().trim()
                : null;
        String accessType = StringUtils.hasText(request.getAccessType())
                ? request.getAccessType().trim()
                : null;
        int updated = innerCrmSupportMapper.bindFiles(
                tenantId,
                bizType,
                bizId,
                sanitizedFileIds,
                expectedBizType,
                request.getPortalOwnerId(),
                accessType);
        log.info("CRM 内部绑定文件完成: tenantId={}, bizType={}, bizId={}, fileCount={}, updated={}, operator={}",
                tenantId, bizType, bizId, sanitizedFileIds.size(), updated, request.getOperatorName());
        return R.ok(updated);
    }

    @PostMapping("/files/register-private")
    @Inner(allowedServices = "cloudflow-service-crm")
    @RepeatSubmit
    @Transactional(rollbackFor = Exception.class)
    public R<Long> registerPrivateFile(@Valid @RequestBody InnerCrmPrivateFileCreateDTO request) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        InnerCrmPrivateFileInsertParam param = new InnerCrmPrivateFileInsertParam();
        param.setTenantId(tenantId);
        param.setFileName(request.getFileName().trim());
        param.setStoragePath(request.getStoragePath().trim());
        param.setUrl(request.getUrl() != null ? request.getUrl().trim() : "");
        param.setStorageType(StringUtils.hasText(request.getStorageType())
                ? request.getStorageType().trim()
                : DEFAULT_STORAGE_TYPE);
        param.setFileSize(request.getFileSize());
        param.setFileType(StringUtils.hasText(request.getFileType())
                ? request.getFileType().trim()
                : DEFAULT_PRIVATE_FILE_TYPE);
        param.setCreateBy(resolveUploader(request.getUploaderId()));
        param.setCreateTime(LocalDateTime.now());
        param.setDeleted(0);
        param.setRemark(request.getRemark());
        param.setFileHash(request.getFileHash());
        param.setStorageBucket(request.getStorageBucket());
        param.setObjectKey(request.getObjectKey());
        param.setAccessType(ACCESS_PRIVATE);
        param.setBizType(request.getBizType().trim());
        param.setBizId(request.getBizId().trim());
        param.setRefCount(1);

        int rows = innerCrmSupportMapper.insertPrivateFile(param);
        if (rows <= 0 || param.getFileId() == null) {
            return R.fail("私有文件元数据登记失败");
        }
        return R.ok(param.getFileId());
    }

    private Long resolveTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            tenantId = UserContext.getTenantId();
        }
        return tenantId;
    }

    private String resolveUploader(String uploaderId) {
        if (StringUtils.hasText(uploaderId)) {
            return uploaderId.trim();
        }
        Long currentUserId = UserContext.getUserId();
        if (currentUserId != null) {
            return String.valueOf(currentUserId);
        }
        String currentUserName = UserContext.getUserName();
        return StringUtils.hasText(currentUserName) ? currentUserName.trim() : "";
    }

    private List<Long> sanitizeIds(List<Long> rawIds) {
        if (rawIds == null || rawIds.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> deduplicated = new LinkedHashSet<>();
        for (Long id : rawIds) {
            if (id != null && id > 0L) {
                deduplicated.add(id);
            }
        }
        return new ArrayList<>(deduplicated);
    }
}
