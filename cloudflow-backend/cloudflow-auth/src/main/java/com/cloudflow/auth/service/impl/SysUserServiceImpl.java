package com.cloudflow.auth.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysDept;
import com.cloudflow.auth.domain.SysRole;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.domain.SysUserRole;
import com.cloudflow.auth.domain.SysUserPost;
import com.cloudflow.auth.domain.dto.SysUserQueryDTO;
import com.cloudflow.auth.domain.dto.UserInfo;
import com.cloudflow.auth.domain.vo.SysUserOptionVO;
import com.cloudflow.auth.domain.vo.SysUserSensitiveVO;
import com.cloudflow.auth.domain.vo.SysUserVO;
import com.cloudflow.auth.domain.vo.PasswordResetAuditSnapshot;
import com.cloudflow.common.sensitive.context.SensitiveContext;
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.cloudflow.common.tenant.TenantBroker;
import java.util.Arrays;
import java.util.Objects;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.auth.mapper.SysDeptMapper;
import com.cloudflow.auth.mapper.SysRoleMapper;
import com.cloudflow.auth.mapper.SysUserMapper;
import com.cloudflow.auth.mapper.SysUserPostMapper;
import com.cloudflow.auth.mapper.SysUserRoleMapper;
import com.cloudflow.auth.service.ForcePasswordChangeService;
import com.cloudflow.auth.service.InitialPasswordService;
import com.cloudflow.auth.service.ISysMenuService;
import com.cloudflow.auth.service.ISysUserService;
import com.cloudflow.auth.service.PasswordService;
import com.cloudflow.auth.service.PasswordPolicyService;
import com.cloudflow.auth.service.RoleMutexService;
import com.cloudflow.auth.service.UserSessionRevoker;
import com.cloudflow.auth.service.UserDataScopeService;
import com.cloudflow.common.tenant.quota.TenantQuotaService;
import com.cloudflow.common.core.constant.CacheConstants;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.event.PasswordResetByAdminEvent;
import com.cloudflow.common.core.event.UserDisabledEvent;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.audit.annotation.HighRiskAction;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.security.UserDeletionGuardRegistry;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.event.outbox.OutboxEvent;
import com.cloudflow.common.event.outbox.OutboxEventMapper;
import com.cloudflow.common.core.utils.IpUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.time.LocalDateTime;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import com.cloudflow.common.redis.lock.DistributedLock;

/**
 * 用户服务实现
 * 参考 Poco 的缓存架构：
 * - findUserInfo: 按 username 缓存用户信息（含角色+权限）
 * - 用户增删改时自动清除缓存（@CacheEvict）
 */
@Service
public class SysUserServiceImpl implements ISysUserService {

    private static final Logger log = LoggerFactory.getLogger(SysUserServiceImpl.class);

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private SysUserRoleMapper sysUserRoleMapper;

    @Autowired
    private SysUserPostMapper sysUserPostMapper;

    @Autowired
    private SysRoleMapper sysRoleMapper;

    @Autowired
    private SysDeptMapper sysDeptMapper;

    @Autowired
    private ISysMenuService sysMenuService;

    @Autowired
    private TenantQuotaService tenantQuotas;

    @Autowired
    private PasswordService passwordService;

    @Autowired
    private PasswordPolicyService passwordPolicyService;

    @Autowired
    private InitialPasswordService initialPasswordService;

    @Autowired
    private UserSessionRevoker userSessionRevoker;

    @Autowired
    private UserDeletionGuardRegistry userDeletionGuardRegistry;

    @Autowired
    private UserDataScopeService userDataScopeService;

    @Autowired
    private RoleMutexService roleMutexService;

    @Autowired
    private OutboxPublisher outboxPublisher;

    @Autowired
    private OutboxEventMapper outboxEventMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    // ==================== 带缓存的核心方法（参考 Poco） ====================

    @Override
    public UserInfo findUserInfo(String username) {
        return findUserInfo(username, UserContext.getTenantId());
    }

    @Override
    @DistributedLock(key = "'cache:userinfo:' + #tenantId + ':' + #username", waitMs = 500, leaseMs = 10000)
    @Cacheable(value = CacheConstants.USER_DETAILS, key = "#tenantId + ':' + #username", unless = "#result == null")
    public UserInfo findUserInfo(String username, Long tenantId) {
        String nullKey = userInfoNullKey(username, tenantId);
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(nullKey))) {
            return null;
        }
        // 查询用户
        SysUser user = sysUserMapper.selectByUserNameAndTenant(username, tenantId);
        if (user == null) {
            stringRedisTemplate.opsForValue().set(nullKey, "1", 30, TimeUnit.SECONDS);
            return null;
        }

        // 查询角色
        List<SysRole> roles = selectRolesByUserId(user.getUserId());
        Set<String> roleKeys = new HashSet<>();
        List<Long> roleIds = new ArrayList<>();
        for (SysRole role : roles) {
            roleKeys.add(role.getRoleKey());
            roleIds.add(role.getRoleId());
        }

        // 通过角色查询权限（利用菜单缓存）
        Set<String> permissions = new HashSet<>();
        for (Long roleId : roleIds) {
            List<String> permList = sysMenuService.findPermsByRoleId(roleId);
            for (String perm : permList) {
                if (StringUtils.hasText(perm)) {
                    for (String p : perm.trim().split(",")) {
                        if (StringUtils.hasText(p)) {
                            permissions.add(p.trim());
                        }
                    }
                }
            }
        }

        // 多租户管理员与平台总管理员的 userId 各不相同，以 roleKey=admin/platform_admin 作为统一管理员身份。
        if (roleKeys.contains("admin") || roleKeys.contains("platform_admin") || (user.getUserId() != null && user.getUserId() == 1L)) {
            permissions.add("*:*:*");
        }

        return new UserInfo(user, roleKeys, permissions);
    }

    private String userInfoNullKey(String username, Long tenantId) {
        return "cache:null:userinfo:" + (tenantId == null ? "global" : tenantId) + ":" + username;
    }

    @Override
    @CacheEvict(value = CacheConstants.USER_DETAILS, allEntries = true)
    public void evictUserInfoCache(String username) {
        // 仅清除缓存,方法体为空
    }

    // ==================== 原有方法（增加缓存失效） ====================

    @Override
    @CacheEvict(value = CacheConstants.USER_DETAILS, key = "#tenantId + ':' + #username")
    public void evictUserInfoCache(String username, Long tenantId) {
        // Cache eviction only.
    }

    @Override
    public PageResult<SysUserOptionVO> selectUserOptions(PageQuery page) {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null || tenantId <= 0 || UserContext.getUserId() == null) {
            throw new ServiceException("读取同事列表需要有效登录身份", ErrorCodeConstants.UNAUTHORIZED);
        }
        if (page.getPageNum() == null || page.getPageNum() < 1) page.setPageNum(1);
        return PageResult.build(sysUserMapper.selectUserOptions(page.build(), tenantId));
    }

    @Override
    public List<SysUser> selectUserList(SysUser user) {
        return sysUserMapper.selectUserListByFilter(
                UserContext.getTenantId(),
                user.getDeptId(),
                StringUtils.hasText(user.getUserName()) ? user.getUserName() : null,
                StringUtils.hasText(user.getPhonenumber()) ? user.getPhonenumber() : null,
                StringUtils.hasText(user.getStatus()) ? user.getStatus() : null);
    }

    @Override
    public PageResult<SysUserVO> selectUserPage(SysUserQueryDTO query, PageQuery pageQuery) {
        Long tenantId = UserContext.getTenantId();
        List<Long> deptIds = null;
        if (query != null && query.getDeptId() != null && query.getDeptId() > 0L) {
            deptIds = sysDeptMapper.selectSubtreeDeptIds(query.getDeptId(), tenantId);
            if (deptIds == null || deptIds.isEmpty()) {
                deptIds = List.of(query.getDeptId());
            }
        }
        int pageNum = pageQuery != null ? pageQuery.getPageNum() : 1;
        int pageSize = pageQuery != null ? pageQuery.getPageSize() : 20;
        Page<SysUserVO> page = sysUserMapper.selectUserPage(
                new Page<>(pageNum, pageSize),
                tenantId,
                deptIds,
                query != null ? query.getKeyword() : null,
                query != null ? query.getUserName() : null,
                query != null ? query.getPhonenumber() : null,
                query != null ? query.getStatus() : null);
        List<SysUserVO> rows = page.getRecords();
        hydrateUserRoles(rows);
        return PageResult.of(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public SysUserVO selectUserDetailVO(Long userId) {
        SysUser user = selectUserById(userId);
        if (user == null) {
            return null;
        }
        SysUserVO vo = toUserVO(user);
        hydrateUserRoles(List.of(vo));
        hydrateUserDeptAndPosts(List.of(vo));
        return vo;
    }

    @Override
    @HighRiskAction
    @Audit(name = "查看用户联系方式明文", highRisk = true)
    public SysUserSensitiveVO selectUserSensitive(Long userId) {
        if (userId == null || userId <= 0L) {
            throw new ServiceException("用户不存在", ErrorCodeConstants.NOT_FOUND);
        }
        SysUser user = selectUserById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在或无权查看", ErrorCodeConstants.NOT_FOUND);
        }
        SensitiveContext.allowPlaintextForCurrentRequest();
        SysUserSensitiveVO vo = new SysUserSensitiveVO();
        vo.setUserId(user.getUserId());
        vo.setPhonenumber(user.getPhonenumber());
        vo.setEmail(user.getEmail());
        return vo;
    }

    @Override
    public SysUserVO selectUserDetailVOByUserName(String userName) {
        SysUser user = selectUserByUserName(userName);
        if (user == null) {
            return null;
        }
        SysUserVO vo = toUserVO(user);
        hydrateUserRoles(List.of(vo));
        hydrateUserDeptAndPosts(List.of(vo));
        return vo;
    }

    @Override
    public List<SysUserVO> selectUserVOByIds(List<Long> userIds) {
        List<SysUser> users = selectUserByIds(userIds);
        if (users == null || users.isEmpty()) {
            return List.of();
        }
        List<SysUserVO> vos = users.stream().map(this::toUserVO).collect(Collectors.toList());
        hydrateUserRoles(vos);
        hydrateUserDeptAndPosts(vos);
        return vos;
    }

    @Override
    public void updateUserProfile(Long userId, String nickName, String email, String phonenumber) {
        TenantBroker.applyWithoutTenant(ignored -> sysUserMapper.updateUserProfileDirect(userId, nickName, email, phonenumber));
    }

    @Override
    public void changePasswordDirect(Long userId, String encodedPassword, String pwdResetRequired) {
        TenantBroker.applyWithoutTenant(ignored -> sysUserMapper.updatePasswordDirect(userId, encodedPassword, pwdResetRequired));
    }

    private void hydrateUserRoles(List<SysUserVO> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        List<Long> userIds = rows.stream().map(SysUserVO::getUserId).filter(Objects::nonNull).toList();
        if (userIds.isEmpty()) {
            return;
        }
        List<SysUserRole> bindings = sysUserRoleMapper.selectByUserIds(userIds);
        Map<Long, Set<Long>> usersByRole = new HashMap<>();
        for (SysUserRole binding : bindings) {
            usersByRole.computeIfAbsent(binding.getRoleId(), ignored -> new HashSet<>()).add(binding.getUserId());
        }
        List<SysRole> allRoles = usersByRole.isEmpty() ? List.of() : sysRoleMapper.selectBatchIds(usersByRole.keySet());
        Map<Long, List<SysRole>> rolesByUser = new HashMap<>();
        for (SysRole role : allRoles) {
            for (Long uid : usersByRole.getOrDefault(role.getRoleId(), Set.of())) {
                rolesByUser.computeIfAbsent(uid, ignored -> new ArrayList<>()).add(role);
            }
        }
        for (SysUserVO vo : rows) {
            List<SysRole> roles = rolesByUser.getOrDefault(vo.getUserId(), List.of());
            vo.setRoleIds(roles.stream().map(SysRole::getRoleId).toList());
            vo.setRoleNames(roles.stream().map(SysRole::getRoleName).toList());
            if (!roles.isEmpty()) {
                vo.setRole(roles.get(0).getRoleName());
            }
        }
    }

    private void hydrateUserDeptAndPosts(List<SysUserVO> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Set<Long> deptIds = rows.stream()
                .map(SysUserVO::getDeptId)
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toSet());
        Map<Long, String> deptNames = deptIds.isEmpty()
                ? Map.of()
                : sysDeptMapper.selectBatchIds(deptIds).stream()
                        .collect(Collectors.toMap(SysDept::getDeptId, SysDept::getDeptName, (a, b) -> a));
        List<Long> userIds = rows.stream().map(SysUserVO::getUserId).filter(Objects::nonNull).toList();
        Map<Long, List<Long>> postIdsByUser = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<SysUserPost> userPosts = sysUserPostMapper.selectByUserIds(userIds);
            for (SysUserPost up : userPosts) {
                postIdsByUser.computeIfAbsent(up.getUserId(), ignored -> new ArrayList<>()).add(up.getPostId());
            }
        }
        for (SysUserVO vo : rows) {
            if (vo.getDeptName() == null && vo.getDeptId() != null) {
                vo.setDeptName(deptNames.get(vo.getDeptId()));
            }
            if (vo.getPostIds() == null && vo.getUserId() != null) {
                List<Long> posts = postIdsByUser.get(vo.getUserId());
                if (posts != null && !posts.isEmpty()) {
                    vo.setPostIds(posts);
                }
            }
        }
    }

    private SysUserVO toUserVO(SysUser user) {
        SysUserVO vo = new SysUserVO();
        vo.setUserId(user.getUserId());
        vo.setDeptId(user.getDeptId());
        vo.setUserName(user.getUserName());
        vo.setNickName(user.getNickName());
        vo.setEmail(user.getEmail());
        vo.setPhonenumber(user.getPhonenumber());
        vo.setSex(user.getSex());
        vo.setAvatar(user.getAvatar());
        vo.setStatus(user.getStatus());
        vo.setVersion(user.getVersion());
        vo.setPwdResetRequired(user.getPwdResetRequired());
        vo.setLoginIp(user.getLoginIp());
        vo.setLoginDate(user.getLoginDate());
        vo.setTenantId(user.getTenantId());
        vo.setCreateBy(user.getCreateBy());
        vo.setCreateTime(user.getCreateTime());
        vo.setRemark(user.getRemark());
        return vo;
    }

    @Override
    public SysUser selectUserById(Long userId) {
        return sysUserMapper.selectByUserIdAndTenant(userId, UserContext.getTenantId());
    }

    @Override
    public SysUser selectUserByUserName(String userName) {
        return sysUserMapper.selectByUserNameAndTenant(userName, UserContext.getTenantId());
    }

    private List<SysRole> selectRolesByUserId(Long userId) {
        List<SysUserRole> urs = sysUserRoleMapper.selectByUserId(userId);
        if (urs.isEmpty()) return new ArrayList<>();

        List<Long> roleIds = urs.stream().map(SysUserRole::getRoleId).collect(Collectors.toList());
        return sysRoleMapper.selectBatchIds(roleIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertUser(SysUser user) {
        return insertUser(user, null, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertUser(SysUser user, Long[] roleIds, Long[] postIds) {
        validateNickname(user.getNickName());
        user.setCreateTime(LocalDateTime.now());

        Long tenantId = UserContext.getTenantId();
        if (tenantId != null) {
            user.setTenantId(tenantId);
        }

        Long targetTenantId = user.getTenantId();
        tenantQuotas.requireUserCapacity(targetTenantId);
        roleMutexService.assertNoConflict(roleIds, targetTenantId);

        boolean forcePasswordChange = false;
        if (StringUtils.hasText(user.getPassword())) {
            passwordPolicyService.validateOrThrow(user.getPassword(), user);
            user.setPassword(passwordService.encodePassword(user.getPassword()));
        } else {
            user.setPassword(passwordService.encodePassword(initialPasswordService.requireInitialPassword(targetTenantId)));
            forcePasswordChange = true;
        }
        user.setPwdResetRequired(forcePasswordChange ? ForcePasswordChangeService.REQUIRED : ForcePasswordChangeService.NOT_REQUIRED);

        int result = sysUserMapper.insert(user);

        if (result > 0) {
            SysRole defaultRole = sysRoleMapper.selectOneByRoleKey("common", targetTenantId);

            if (defaultRole != null) {
                SysUserRole userRole = new SysUserRole();
                userRole.setUserId(user.getUserId());
                userRole.setRoleId(defaultRole.getRoleId());
                userRole.setTenantId(targetTenantId);
                sysUserRoleMapper.insert(userRole);
            }

            insertUserRole(user, roleIds);
            insertUserPost(user, postIds);
        }

        return result;
    }

    @Override
    @HighRiskAction
    @Audit(name = "更新用户", spel = "#user", oldVal = "@sysUserServiceImpl.selectUserAuditSnapshot(#user.userId)", diff = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CacheConstants.USER_DETAILS, allEntries = true)
    public int updateUser(SysUser user) {
        return updateUser(user, null, null);
    }

    @Override
    @HighRiskAction
    @Audit(name = "更新用户", spel = "#user", oldVal = "@sysUserServiceImpl.selectUserAuditSnapshot(#user.userId)", diff = true, highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CacheConstants.USER_DETAILS, allEntries = true)
    public int updateUser(SysUser user, Long[] roleIds, Long[] postIds) {
        validateNickname(user.getNickName());
        SysUser persisted = sysUserMapper.selectById(user.getUserId());
        Long tenantId = UserContext.getTenantId();
        if (tenantId != null) {
            if (sysUserMapper.countByUserIdAndTenant(user.getUserId(), tenantId) == 0) {
                throw new RuntimeException("无权修改此用户");
            }
        }

        if (StringUtils.hasText(user.getPassword())) {
            SysUser passwordContext = persisted != null ? persisted : user;
            passwordPolicyService.validateOrThrow(user.getPassword(), passwordContext);
            user.setPassword(passwordService.encodePassword(user.getPassword()));
        } else {
            user.setPassword(null);
        }
        if (roleIds != null) {
            roleMutexService.assertNoConflict(roleIds, persisted != null ? persisted.getTenantId() : UserContext.getTenantId());
        }

        if (persisted != null) {
            if (isMaskedPlaceholder(user.getPhonenumber(), SensitiveUtils.maskPhone(persisted.getPhonenumber()))) {
                user.setPhonenumber(persisted.getPhonenumber());
            }
            if (isMaskedPlaceholder(user.getEmail(), SensitiveUtils.maskEmail(persisted.getEmail()))) {
                user.setEmail(persisted.getEmail());
            }
        }

        int rows = sysUserMapper.updateById(user);

        if (roleIds != null) {
            sysUserRoleMapper.deleteByUserId(user.getUserId());
            insertUserRole(user, roleIds);
        }
        replaceUserPostIfSpecified(user, postIds);

        // 同时清除用户菜单树缓存
        sysMenuService.evictUserMenuCache(user.getUserId());
        userDataScopeService.refresh(user.getUserId());
        publishUserDisabledEventIfNeeded(persisted, user);
        revokeSessionIfNeeded(persisted, user, roleIds != null);

        return rows;
    }

    private void validateNickname(String nickname) {
        if (nickname != null && nickname.length() > 100) {
            throw new ServiceException("用户昵称不能超过100字符", ErrorCodeConstants.BAD_REQUEST);
        }
    }

    private boolean isMaskedPlaceholder(String incoming, String maskedPersisted) {
        if (!StringUtils.hasText(incoming)) {
            return false;
        }
        String trimmed = incoming.trim();
        if (trimmed.equals(maskedPersisted)) {
            return true;
        }
        return trimmed.contains("***");
    }

    private void insertUserRole(SysUser user, Long[] roleIds) {
        if (roleIds != null && roleIds.length > 0) {
            Long tenantId = user.getTenantId() != null ? user.getTenantId() : UserContext.getTenantId();
            for (Long roleId : roleIds) {
                SysUserRole ur = new SysUserRole();
                ur.setUserId(user.getUserId());
                ur.setRoleId(roleId);
                ur.setTenantId(tenantId);
                sysUserRoleMapper.insert(ur);
            }
        }
    }

    private void replaceUserPostIfSpecified(SysUser user, Long[] postIds) {
        if (postIds == null) {
            return;
        }
        sysUserPostMapper.deleteByUserId(user.getUserId());
        insertUserPost(user, postIds);
    }

    private void insertUserPost(SysUser user, Long[] postIds) {
        if (postIds == null || postIds.length == 0) {
            return;
        }

        Long tenantId = user.getTenantId() != null ? user.getTenantId() : UserContext.getTenantId();
        for (Long postId : postIds) {
            if (postId == null) {
                continue;
            }
            SysUserPost userPost = new SysUserPost();
            userPost.setUserId(user.getUserId());
            userPost.setPostId(postId);
            userPost.setTenantId(tenantId);
            sysUserPostMapper.insert(userPost);
        }
    }

    @Override
    @HighRiskAction
    @Audit(name = "删除用户", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public int deleteUserByIds(Long[] userIds) {
        Long tenantId = UserContext.getTenantId();

        for (Long userId : userIds) {
            // 先查出用户名用于清除缓存
            SysUser existingUser = sysUserMapper.selectById(userId);
            if (existingUser != null) {
                assertDeletionAllowed(userId);
                evictUserInfoCache(existingUser.getUserName(), existingUser.getTenantId());
                sysMenuService.evictUserMenuCache(userId);
                userSessionRevoker.revokeByUserId(userId);
                userDataScopeService.clear(existingUser.getTenantId(), userId);
            }

            sysUserMapper.softDeleteByUserIdAndTenant(userId, tenantId);
            sysUserRoleMapper.deleteByUserId(userId);
            sysUserPostMapper.deleteByUserId(userId);
        }
        return userIds.length;
    }

    public SysUserVO selectUserAuditSnapshot(Long userId) {
        return selectUserDetailVO(userId);
    }

    /** 不读取密码；每次真实重置发布的唯一事件使重复重置也有审计依据。 */
    public PasswordResetAuditSnapshot selectCredentialAuditSnapshot(Long userId) {
        SysUser user = sysUserMapper.selectCredentialMeta(userId, UserContext.getTenantId());
        if (user == null) {
            return null;
        }
        String resetEventId = sysUserMapper.selectLatestAdminPasswordResetEventId(user.getTenantId(), userId);
        return new PasswordResetAuditSnapshot(user.getUserId(), user.getTenantId(),
                ForcePasswordChangeService.REQUIRED.equals(user.getPwdResetRequired()), resetEventId);
    }

    private void assertDeletionAllowed(Long userId) {
        List<String> blockingRefs = userDeletionGuardRegistry.findBlockingReferences(userId);
        if (!blockingRefs.isEmpty()) {
            throw new ServiceException("用户仍存在业务关联，禁止删除: " + String.join("; ", blockingRefs),
                    ErrorCodeConstants.CONCURRENT_MODIFICATION);
        }
    }

    private void revokeSessionIfNeeded(SysUser persisted, SysUser incoming, boolean roleChanged) {
        if (persisted == null || incoming == null) {
            return;
        }
        boolean disabledNow = "1".equals(incoming.getStatus()) && !"1".equals(persisted.getStatus());
        if (disabledNow || roleChanged) {
            userSessionRevoker.revokeByUserId(incoming.getUserId());
        }
    }

    private void publishUserDisabledEventIfNeeded(SysUser persisted, SysUser incoming) {
        if (persisted == null || incoming == null || incoming.getUserId() == null) {
            return;
        }
        if (!"1".equals(incoming.getStatus()) || "1".equals(persisted.getStatus())) {
            return;
        }

        UserDisabledEvent event = new UserDisabledEvent();
        event.setUserId(incoming.getUserId());
        event.setUserName(StringUtils.hasText(incoming.getNickName()) ? incoming.getNickName() : incoming.getUserName());
        event.setDeptId(incoming.getDeptId() != null ? incoming.getDeptId() : persisted.getDeptId());
        event.setDisabledAt(LocalDateTime.now());

        try {
            BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                    .eventType("USER_DISABLED")
                    .sourceModule("cloudflow-auth")
                    .sourceId(incoming.getUserId())
                    .tenantId(incoming.getTenantId() != null ? incoming.getTenantId() : persisted.getTenantId())
                    .payload(objectMapper.writeValueAsString(event))
                    .build();
            outboxPublisher.publish(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("用户停用事件序列化失败", e);
        }
    }

    @Override
    @HighRiskAction
    @Audit(name = "重置用户密码", highRisk = true, diff = true,
            spel = "#target.selectCredentialAuditSnapshot(#p0)")
    @Transactional(rollbackFor = Exception.class)
    public int resetPwd(Long userId, String password) {
        Long tenantId = UserContext.getTenantId();
        if (tenantId != null) {
            if (sysUserMapper.countByUserIdAndTenant(userId, tenantId) == 0) {
                throw new RuntimeException("无权重置此用户密码");
            }
        }

        // 清除用户缓存
        SysUser existingUser = sysUserMapper.selectById(userId);
        if (existingUser != null) {
            evictUserInfoCache(existingUser.getUserName(), existingUser.getTenantId());
        }

        SysUser user = new SysUser();
        user.setUserId(userId);
        user.setPassword(passwordService.encodePassword(password));
        user.setPwdResetRequired(ForcePasswordChangeService.REQUIRED);
        int rows = sysUserMapper.updateById(user);
        if (rows > 0 && existingUser != null) {
            userSessionRevoker.revokeByUserId(userId);
            publishPasswordResetEvent(existingUser);
        }
        return rows;
    }

    @Override
    public String checkUserNameUnique(SysUser user) {
        SysUser info = sysUserMapper.selectByUserNameAndTenant(user.getUserName(), UserContext.getTenantId());
        if (info != null && !info.getUserId().equals(user.getUserId())) {
            return "1";
        }
        return "0";
    }

    @Override
    public String checkPhoneUnique(SysUser user) {
        SysUser info = sysUserMapper.selectByPhoneAndTenant(user.getPhonenumber(), UserContext.getTenantId());
        if (info != null && !info.getUserId().equals(user.getUserId())) {
            return "1";
        }
        return "0";
    }

    @Override
    public String checkEmailUnique(SysUser user) {
        SysUser info = sysUserMapper.selectByEmailAndTenant(user.getEmail(), UserContext.getTenantId());
        if (info != null && !info.getUserId().equals(user.getUserId())) {
            return "1";
        }
        return "0";
    }

    @Override
    public String selectUserRoleGroup(String userName) {
        return "";
    }

    @Override
    public List<SysUser> selectUserByIds(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return new ArrayList<>();
        }
        
        return sysUserMapper.selectBatchIds(userIds);
    }

    private void publishPasswordResetEvent(SysUser user) {
        if (user == null || user.getUserId() == null) {
            return;
        }
        try {
            PasswordResetByAdminEvent event = new PasswordResetByAdminEvent();
            event.setUserId(user.getUserId());
            event.setUserName(user.getUserName());
            event.setTenantId(user.getTenantId());
            event.setOperatorId(UserContext.getUserId());
            event.setOperatorName(StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system");
            event.setOperatorIp(resolveClientIp());
            event.setResetAt(LocalDateTime.now());

            BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                    .eventType("PASSWORD_RESET_BY_ADMIN")
                    .sourceModule("cloudflow-auth")
                    .sourceId(user.getUserId())
                    .tenantId(user.getTenantId())
                    .payload(objectMapper.writeValueAsString(event))
                    .build();
            outboxPublisher.publish(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("密码重置事件序列化失败", e);
        }
    }

    private String resolveClientIp() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null && attributes.getRequest() != null) {
            return IpUtils.getIpAddr(attributes.getRequest());
        }
        return "unknown";
    }

}
