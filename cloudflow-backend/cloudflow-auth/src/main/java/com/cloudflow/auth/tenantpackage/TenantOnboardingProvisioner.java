package com.cloudflow.auth.tenantpackage;

import com.cloudflow.auth.domain.SysDept;
import com.cloudflow.auth.domain.SysDictData;
import com.cloudflow.auth.domain.SysDictType;
import com.cloudflow.auth.domain.SysRole;
import com.cloudflow.auth.domain.SysRoleMenu;
import com.cloudflow.auth.domain.SysTenant;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.domain.SysUserRole;
import com.cloudflow.auth.mapper.AuthSessionMapper;
import com.cloudflow.auth.mapper.SysDeptMapper;
import com.cloudflow.auth.mapper.SysDictDataMapper;
import com.cloudflow.auth.mapper.SysDictTypeMapper;
import com.cloudflow.auth.mapper.SysRoleMapper;
import com.cloudflow.auth.mapper.SysRoleMenuMapper;
import com.cloudflow.auth.mapper.SysUserMapper;
import com.cloudflow.auth.mapper.SysUserRoleMapper;
import com.cloudflow.auth.service.ForcePasswordChangeService;
import com.cloudflow.auth.service.PasswordService;
import com.cloudflow.common.tenant.TenantBroker;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 新企业租户一键开户初始化引导器（幂等可重入）：
 * 自动创建根部门、企业超级管理员角色（按套餐有效菜单授权）、默认 admin 管理员账号（强制首次改密）
 * 并克隆基准字典类型与字典项。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantOnboardingProvisioner {

    private static final long TEMPLATE_TENANT_ID = 100000L;
    private static final String DEFAULT_ADMIN_ROLE_KEY = "tenant_admin";
    private static final String DEFAULT_ADMIN_USERNAME = "admin";
    private static final String PWD_UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String PWD_LOWER = "abcdefghjkmnpqrstuvwxyz";
    private static final String PWD_DIGITS = "23456789";
    private static final String PWD_SYMBOLS = "@#$%!";
    private static final String PWD_ALL = PWD_UPPER + PWD_LOWER + PWD_DIGITS + PWD_SYMBOLS;

    private final SysDeptMapper sysDeptMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysRoleMenuMapper sysRoleMenuMapper;
    private final SysUserMapper sysUserMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final AuthSessionMapper authSessionMapper;
    private final SysDictTypeMapper sysDictTypeMapper;
    private final SysDictDataMapper sysDictDataMapper;
    private final PasswordService passwordService;
    private final ObjectMapper objectMapper;

    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional(rollbackFor = Exception.class)
    public TenantProvisionResultVO provision(SysTenant tenant, String operatorId) {
        if (tenant == null || tenant.getTenantId() == null || tenant.getTenantId() <= 0) {
            throw new IllegalArgumentException("待初始化的租户信息无效");
        }
        Long tenantId = tenant.getTenantId();
        String actor = StringUtils.hasText(operatorId) ? operatorId : "system";
        LocalDateTime now = LocalDateTime.now();

        return TenantBroker.applyAs(tenantId, ignored -> {
            // 1. 根部门（幂等检查）
            List<SysDept> existingDepts = sysDeptMapper.selectActiveByTenant(tenantId);
            Long rootDeptId = null;
            boolean deptAlreadyExisted = false;
            if (existingDepts != null && !existingDepts.isEmpty()) {
                for (SysDept d : existingDepts) {
                    if (Long.valueOf(0L).equals(d.getParentId())) {
                        rootDeptId = d.getDeptId();
                        deptAlreadyExisted = true;
                        break;
                    }
                }
                if (rootDeptId == null) {
                    rootDeptId = existingDepts.get(0).getDeptId();
                    deptAlreadyExisted = true;
                }
            } else {
                SysDept root = new SysDept();
                root.setTenantId(tenantId);
                root.setParentId(0L);
                root.setAncestors("0");
                root.setDeptName(StringUtils.hasText(tenant.getTenantName()) ? tenant.getTenantName() : tenant.getTenantCode());
                root.setOrderNum(0);
                root.setPhone(tenant.getContactPhone());
                root.setEmail(tenant.getContactEmail());
                root.setStatus("0");
                root.setDeleted(0);
                root.setVersion(0);
                sysDeptMapper.insert(root);
                rootDeptId = root.getDeptId();
            }

            // 2. 企业超级管理员角色（幂等检查）
            SysRole adminRole = sysRoleMapper.selectOneByRoleKey(DEFAULT_ADMIN_ROLE_KEY, tenantId);
            boolean roleAlreadyExisted = adminRole != null;
            if (adminRole == null) {
                adminRole = new SysRole();
                adminRole.setTenantId(tenantId);
                adminRole.setRoleName("企业超级管理员");
                adminRole.setRoleKey(DEFAULT_ADMIN_ROLE_KEY);
                adminRole.setRoleSort(1);
                adminRole.setStatus("0");
                adminRole.setDsType(0); // 0=全部数据权限
                adminRole.setDeleted(0);
                adminRole.setVersion(0);
                adminRole.setCreateBy(actor);
                adminRole.setUpdateBy(actor);
                adminRole.setCreateTime(now);
                adminRole.setUpdateTime(now);
                sysRoleMapper.insert(adminRole);
            }

            // 3. 按租户有效套餐菜单绑定角色菜单（去重）
            List<Long> effectiveMenus = parseEffectiveMenuIds(tenant.getEffectiveMenuIds());
            List<Long> existingMenus = sysRoleMenuMapper.selectMenuIdsByRoleId(adminRole.getRoleId());
            Set<Long> boundSet = existingMenus == null ? new HashSet<>() : new HashSet<>(existingMenus);
            int menusBound = 0;
            for (Long menuId : effectiveMenus) {
                if (menuId != null && menuId > 0 && boundSet.add(menuId)) {
                    SysRoleMenu rm = new SysRoleMenu();
                    rm.setRoleId(adminRole.getRoleId());
                    rm.setMenuId(menuId);
                    rm.setTenantId(tenantId);
                    sysRoleMenuMapper.insert(rm);
                    menusBound++;
                }
            }

            // 4. 默认企业管理员账号（强制首次登录修改密码）
            SysUser adminUser = TenantBroker.applyWithoutTenant(
                    unused -> authSessionMapper.selectUserByUsernameAndTenant(DEFAULT_ADMIN_USERNAME, tenantId));
            boolean userAlreadyExisted = adminUser != null;
            String oneTimePassword = null;
            if (adminUser == null) {
                oneTimePassword = generateStrongInitialPassword();
                adminUser = new SysUser();
                adminUser.setTenantId(tenantId);
                adminUser.setDeptId(rootDeptId);
                adminUser.setUserName(DEFAULT_ADMIN_USERNAME);
                adminUser.setNickName(StringUtils.hasText(tenant.getContactName()) ? tenant.getContactName() : "企业管理员");
                adminUser.setEmail(tenant.getContactEmail());
                adminUser.setPhonenumber(tenant.getContactPhone());
                adminUser.setSex("0");
                adminUser.setPassword(passwordService.encodePassword(oneTimePassword));
                adminUser.setStatus("0");
                adminUser.setDeleted(0);
                adminUser.setVersion(0);
                adminUser.setPwdResetRequired(ForcePasswordChangeService.REQUIRED);
                adminUser.setCreateBy(actor);
                adminUser.setCreateTime(now);
                adminUser.setRemark("SaaS开户自动初始化的企业超级管理员");
                sysUserMapper.insert(adminUser);

                SysUserRole ur = new SysUserRole();
                ur.setUserId(adminUser.getUserId());
                ur.setRoleId(adminRole.getRoleId());
                ur.setTenantId(tenantId);
                sysUserRoleMapper.insert(ur);
            }

            // 5. 基准字典克隆（仅当前租户无字典且非基准租户时执行）
            int[] dictCounts = cloneBaselineDictsIfEmpty(tenantId, actor, now);

            boolean alreadyProvisioned = deptAlreadyExisted && roleAlreadyExisted && userAlreadyExisted;
            log.info("租户开户初始化完成: tenantId={}, tenantCode={}, rootDeptId={}, adminUserId={}, menusBound={}, dictTypes={}, dictData={}",
                    tenantId, tenant.getTenantCode(), rootDeptId, adminUser.getUserId(), menusBound, dictCounts[0], dictCounts[1]);
            return new TenantProvisionResultVO(
                    tenantId,
                    tenant.getTenantCode(),
                    rootDeptId,
                    adminRole.getRoleId(),
                    adminUser.getUserId(),
                    adminUser.getUserName(),
                    oneTimePassword,
                    menusBound,
                    dictCounts[0],
                    dictCounts[1],
                    alreadyProvisioned);
        });
    }

    private int[] cloneBaselineDictsIfEmpty(Long targetTenantId, String actor, LocalDateTime now) {
        if (Long.valueOf(TEMPLATE_TENANT_ID).equals(targetTenantId)) {
            return new int[]{0, 0};
        }
        List<SysDictType> currentTypes = sysDictTypeMapper.selectActiveAll();
        if (currentTypes != null && !currentTypes.isEmpty()) {
            return new int[]{0, 0};
        }
        List<SysDictType> templateTypes = TenantBroker.applyAs(TEMPLATE_TENANT_ID, ignored -> sysDictTypeMapper.selectActiveAll());
        List<SysDictData> templateData = TenantBroker.applyAs(TEMPLATE_TENANT_ID, ignored -> sysDictDataMapper.selectAllActiveOrderByTypeAndSort());
        int typesCloned = 0;
        int dataCloned = 0;
        if (templateTypes != null) {
            for (SysDictType src : templateTypes) {
                SysDictType copy = new SysDictType();
                copy.setTenantId(targetTenantId);
                copy.setDictName(src.getDictName());
                copy.setDictType(src.getDictType());
                copy.setStatus(StringUtils.hasText(src.getStatus()) ? src.getStatus() : "0");
                copy.setRemark(src.getRemark());
                copy.setCreateBy(actor);
                copy.setUpdateBy(actor);
                copy.setCreateTime(now);
                copy.setUpdateTime(now);
                sysDictTypeMapper.insert(copy);
                typesCloned++;
            }
        }
        if (templateData != null) {
            for (SysDictData src : templateData) {
                SysDictData copy = new SysDictData();
                copy.setTenantId(targetTenantId);
                copy.setDictSort(src.getDictSort());
                copy.setDictLabel(src.getDictLabel());
                copy.setDictValue(src.getDictValue());
                copy.setDictType(src.getDictType());
                copy.setCssClass(src.getCssClass());
                copy.setListClass(src.getListClass());
                copy.setIsDefault(src.getIsDefault());
                copy.setStatus(StringUtils.hasText(src.getStatus()) ? src.getStatus() : "0");
                copy.setRemark(src.getRemark());
                copy.setCreateBy(actor);
                copy.setUpdateBy(actor);
                copy.setCreateTime(now);
                copy.setUpdateTime(now);
                sysDictDataMapper.insert(copy);
                dataCloned++;
            }
        }
        return new int[]{typesCloned, dataCloned};
    }

    private List<Long> parseEffectiveMenuIds(String rawJson) {
        if (!StringUtils.hasText(rawJson)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(rawJson, new TypeReference<List<Long>>() { });
        } catch (Exception e) {
            log.warn("解析租户套餐菜单集合失败，跳过自动菜单绑定: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    public String generateStrongInitialPassword() {
        StringBuilder sb = new StringBuilder(12);
        sb.append(PWD_UPPER.charAt(secureRandom.nextInt(PWD_UPPER.length())));
        sb.append(PWD_LOWER.charAt(secureRandom.nextInt(PWD_LOWER.length())));
        sb.append(PWD_DIGITS.charAt(secureRandom.nextInt(PWD_DIGITS.length())));
        sb.append(PWD_SYMBOLS.charAt(secureRandom.nextInt(PWD_SYMBOLS.length())));
        for (int i = 4; i < 12; i++) {
            sb.append(PWD_ALL.charAt(secureRandom.nextInt(PWD_ALL.length())));
        }
        return sb.toString();
    }
}
