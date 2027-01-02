package com.cloudflow.auth.platform;

import com.cloudflow.auth.controller.AuthController;
import com.cloudflow.auth.domain.SysMenu;
import com.cloudflow.auth.domain.SysTenant;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.domain.dto.SwitchTenantDTO;
import com.cloudflow.auth.domain.dto.UserInfo;
import com.cloudflow.auth.domain.vo.AuthBootstrapVO;
import com.cloudflow.auth.domain.vo.AuthTenantOptionVO;
import com.cloudflow.auth.domain.vo.SwitchTenantVO;
import com.cloudflow.auth.domain.vo.SysMenuTreeVO;
import com.cloudflow.auth.mapper.AuthSessionMapper;
import com.cloudflow.auth.mapper.SysMenuMapper;
import com.cloudflow.auth.service.CaptchaService;
import com.cloudflow.auth.service.ISysUserService;
import com.cloudflow.auth.service.impl.AuthSessionServiceImpl;
import com.cloudflow.auth.service.impl.SysMenuServiceImpl;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.permission.TenantPermissionPolicy;
import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.core.utils.SecurityUtils;
import com.cloudflow.common.security.core.TokenService;
import com.cloudflow.common.security.service.CurrentPermissionService;
import com.cloudflow.common.tenant.TenantConfigProperties;
import com.cloudflow.common.tenant.TenantContext;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 平台总控与业务企业租户解耦单元测试（覆盖菜单边界、租户切换守卫与默认租户排序）。
 */
class PlatformDecouplingTest {

    private static final Long PLATFORM_TENANT_ID = 900000L;
    private static final Long PLATFORM_ADMIN_USER_ID = 900001L;
    private static final Long XINYUAN_TENANT_ID = 100000L;
    private static final Long XINYUAN_ADMIN_USER_ID = 1L;
    private static final Long ZHONGTAI_TENANT_ID = 100045L;
    private static final Long ZHONGTAI_ADMIN_USER_ID = 450001L;

    private PlatformAccessProperties platformProperties;

    @BeforeEach
    void setUp() {
        platformProperties = new PlatformAccessProperties();
        platformProperties.setManagementTenantId(PLATFORM_TENANT_ID);
        platformProperties.setAdministratorUserIds(Set.of(PLATFORM_ADMIN_USER_ID));
        UserContext.clear();
        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
        TenantContext.clear();
    }

    @Test
    void ordinaryTenantAdminNeverReceivesPlatformMenus() throws Exception {
        SysMenuServiceImpl menuService = buildMenuService();

        // 1. xinyuan (100000) 普通企业超管（原 userId=1）不再看到平台级菜单
        UserContext.setUserId(XINYUAN_ADMIN_USER_ID);
        UserContext.setTenantId(XINYUAN_TENANT_ID);
        UserContext.setRoles(Set.of("admin"));
        List<SysMenuTreeVO> xinyuanTree = menuService.selectMenuTreeByUserId(XINYUAN_ADMIN_USER_ID);
        Set<Long> xinyuanIds = collectMenuIds(xinyuanTree);
        assertTrue(xinyuanIds.contains(600L));
        assertTrue(xinyuanIds.contains(800L));
        assertFalse(xinyuanIds.contains(605L));
        assertFalse(xinyuanIds.contains(1970L));
        assertFalse(xinyuanIds.contains(1973L));
        assertFalse(xinyuanIds.contains(1987L));

        // 2. zhongtai (100045) 普通企业超管同样看不到平台级菜单（且角色权限配置列表也不暴露平台菜单）
        UserContext.setUserId(ZHONGTAI_ADMIN_USER_ID);
        UserContext.setTenantId(ZHONGTAI_TENANT_ID);
        UserContext.setRoles(Set.of("admin"));
        List<SysMenu> zhongtaiList = menuService.selectMenuList(new SysMenu(), ZHONGTAI_ADMIN_USER_ID);
        assertTrue(zhongtaiList.stream().noneMatch(m -> Long.valueOf(605L).equals(m.getMenuId())));
        assertTrue(zhongtaiList.stream().noneMatch(m -> Long.valueOf(1970L).equals(m.getMenuId())));

        // 3. 平台总管理员在平台总控空间 (900000) 仅拿到纯平台控制面菜单，不混入单企业 CRM 菜单
        UserContext.setUserId(PLATFORM_ADMIN_USER_ID);
        UserContext.setTenantId(PLATFORM_TENANT_ID);
        UserContext.setRoles(Set.of("platform_admin"));
        assertTrue(SecurityUtils.isAdmin());
        List<SysMenuTreeVO> platformTree = menuService.selectMenuTreeByUserId(PLATFORM_ADMIN_USER_ID);
        Set<Long> platformIds = collectMenuIds(platformTree);
        assertTrue(platformIds.contains(605L));
        assertTrue(platformIds.contains(1970L));
        assertTrue(platformIds.contains(1973L));
        assertTrue(platformIds.contains(1987L));
        assertFalse(platformIds.contains(800L));

        // 4. 平台总管理员切入中泰 (100045) 排障时，获得中泰业务菜单并自动隐藏平台级菜单
        UserContext.setUserId(PLATFORM_ADMIN_USER_ID);
        UserContext.setTenantId(ZHONGTAI_TENANT_ID);
        UserContext.setRoles(Set.of("platform_admin"));
        List<SysMenuTreeVO> impersonatedTree = menuService.selectMenuTreeByUserId(PLATFORM_ADMIN_USER_ID);
        Set<Long> impersonatedIds = collectMenuIds(impersonatedTree);
        assertTrue(impersonatedIds.contains(600L));
        assertTrue(impersonatedIds.contains(800L));
        assertFalse(impersonatedIds.contains(605L));
        assertFalse(impersonatedIds.contains(1970L));
    }

    @Test
    void bootstrapPinsPlatformFirstAndDefaultsToEnterpriseTenant() {
        List<AuthTenantOptionVO> dbTenants = List.of(
                new AuthTenantOptionVO(ZHONGTAI_TENANT_ID, "zhongtai", "上海中泰质量技术服务有限公司"),
                new AuthTenantOptionVO(XINYUAN_TENANT_ID, "xinyuan", "星源云流数字科技有限公司"),
                new AuthTenantOptionVO(PLATFORM_TENANT_ID, "platform", "云流平台总控台"));

        AuthSessionMapper mapper = (AuthSessionMapper) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{AuthSessionMapper.class},
                (proxy, method, args) -> {
                    if ("selectActiveTenants".equals(method.getName())) {
                        return dbTenants;
                    }
                    return null;
                });
        CaptchaService captchaService = new CaptchaService() {
            @Override
            public boolean isCaptchaEnabled() {
                return false;
            }
        };
        TenantConfigProperties tenantConfig = new TenantConfigProperties();
        tenantConfig.setDefaultTenantId(XINYUAN_TENANT_ID);

        AuthSessionServiceImpl sessionService = new AuthSessionServiceImpl(
                mapper, captchaService, null, null, null, null, null, null, null,
                null, null, null, null, null, tenantConfig, null, null, null, platformProperties);

        AuthBootstrapVO bootstrap = sessionService.getBootstrap(null);
        assertEquals("xinyuan", bootstrap.getDefaultTenantCode());
        assertEquals(3, bootstrap.getTenants().size());
        assertEquals("platform", bootstrap.getTenants().get(0).getTenantCode());
        assertTrue(bootstrap.getTenants().get(0).isPlatform());
        assertEquals("xinyuan", bootstrap.getTenants().get(1).getTenantCode());
        assertFalse(bootstrap.getTenants().get(1).isPlatform());
        assertEquals("zhongtai", bootstrap.getTenants().get(2).getTenantCode());
    }

    @Test
    void onlyPlatformAdminCanSwitchTenants() {
        Map<Long, SysUser> userStore = new HashMap<>();
        userStore.put(ZHONGTAI_ADMIN_USER_ID, buildUser(ZHONGTAI_ADMIN_USER_ID, ZHONGTAI_TENANT_ID, "admin"));
        userStore.put(XINYUAN_ADMIN_USER_ID, buildUser(XINYUAN_ADMIN_USER_ID, XINYUAN_TENANT_ID, "admin"));
        userStore.put(PLATFORM_ADMIN_USER_ID, buildUser(PLATFORM_ADMIN_USER_ID, PLATFORM_TENANT_ID, "superadmin"));

        Map<Long, SysTenant> tenantStore = new HashMap<>();
        tenantStore.put(PLATFORM_TENANT_ID, buildTenant(PLATFORM_TENANT_ID, "platform", "云流平台总控台"));
        tenantStore.put(XINYUAN_TENANT_ID, buildTenant(XINYUAN_TENANT_ID, "xinyuan", "星源云流数字科技有限公司"));
        tenantStore.put(ZHONGTAI_TENANT_ID, buildTenant(ZHONGTAI_TENANT_ID, "zhongtai", "上海中泰质量技术服务有限公司"));

        AuthSessionMapper mapper = (AuthSessionMapper) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{AuthSessionMapper.class},
                (proxy, method, args) -> {
                    if ("selectUserById".equals(method.getName())) {
                        return userStore.get(args[0]);
                    }
                    if ("selectTenantById".equals(method.getName())) {
                        return tenantStore.get(args[0]);
                    }
                    return null;
                });

        ISysUserService userService = (ISysUserService) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{ISysUserService.class},
                (proxy, method, args) -> {
                    if ("findUserInfo".equals(method.getName())) {
                        Long tid = (Long) args[1];
                        if (PLATFORM_TENANT_ID.equals(tid)) {
                            return new UserInfo(userStore.get(PLATFORM_ADMIN_USER_ID), Set.of("platform_admin"), Set.of("*:*:*"));
                        }
                        if (XINYUAN_TENANT_ID.equals(tid)) {
                            return new UserInfo(userStore.get(XINYUAN_ADMIN_USER_ID), Set.of("admin"), Set.of("*:*:*"));
                        }
                        return new UserInfo(userStore.get(ZHONGTAI_ADMIN_USER_ID), Set.of("admin"), Set.of("*:*:*"));
                    }
                    return null;
                });

        AtomicReference<LoginSessionPrincipal> currentPrincipal = new AtomicReference<>();
        AtomicReference<LoginSessionPrincipal> createdPrincipal = new AtomicReference<>();
        TokenService tokenService = new TokenService() {
            @Override
            public LoginSessionPrincipal verifyToken(String token) {
                return currentPrincipal.get();
            }

            @Override
            public void deleteToken(String token) {
                // 测试替身无需处理 Redis
            }

            @Override
            public String createToken(LoginSessionPrincipal principal) {
                createdPrincipal.set(principal);
                return "switched-token-" + principal.getTenantId();
            }

            @Override
            public long getExpirationSeconds() {
                return 3600L;
            }
        };

        AuthController controller = new AuthController(
                tokenService, null, mapper, null, null, userService, null, null, null,
                new TenantConfigProperties(), null, null, null, null, null, null, null, null, null,
                platformProperties);

        HttpServletRequest req = mockRequest("Bearer demo-token");
        HttpServletResponse resp = mockResponse();

        // 1. 普通中泰企业超管禁止切租户
        currentPrincipal.set(LoginSessionPrincipal.builder()
                .userId(ZHONGTAI_ADMIN_USER_ID)
                .tenantId(ZHONGTAI_TENANT_ID)
                .ownerTenantId(ZHONGTAI_TENANT_ID)
                .roleKeys(new LinkedHashSet<>(Set.of("admin")))
                .build());
        SwitchTenantDTO toXinyuan = new SwitchTenantDTO();
        toXinyuan.setTenantId(XINYUAN_TENANT_ID);
        ServiceException zhongtaiDenied = assertThrows(ServiceException.class,
                () -> controller.switchTenant(toXinyuan, req, resp));
        assertEquals(403, zhongtaiDenied.getCode());

        // 2. 解耦后的星源企业超管同样禁止切租户
        currentPrincipal.set(LoginSessionPrincipal.builder()
                .userId(XINYUAN_ADMIN_USER_ID)
                .tenantId(XINYUAN_TENANT_ID)
                .ownerTenantId(XINYUAN_TENANT_ID)
                .roleKeys(new LinkedHashSet<>(Set.of("admin")))
                .build());
        SwitchTenantDTO toZhongtai = new SwitchTenantDTO();
        toZhongtai.setTenantId(ZHONGTAI_TENANT_ID);
        ServiceException xinyuanDenied = assertThrows(ServiceException.class,
                () -> controller.switchTenant(toZhongtai, req, resp));
        assertEquals(403, xinyuanDenied.getCode());

        // 3. 独立平台总管理员可切入中泰并可切回平台总控台，ownerTenantId 始终保持 900000
        currentPrincipal.set(LoginSessionPrincipal.builder()
                .userId(PLATFORM_ADMIN_USER_ID)
                .tenantId(PLATFORM_TENANT_ID)
                .ownerTenantId(PLATFORM_TENANT_ID)
                .roleKeys(new LinkedHashSet<>(Set.of("platform_admin")))
                .build());
        R<SwitchTenantVO> switchInto = controller.switchTenant(toZhongtai, req, resp);
        assertTrue(switchInto.isSuccess());
        assertNotNull(switchInto.getData());
        assertEquals(ZHONGTAI_TENANT_ID, switchInto.getData().getTenantId());
        assertEquals(PLATFORM_TENANT_ID, createdPrincipal.get().getOwnerTenantId());

        currentPrincipal.set(createdPrincipal.get());
        SwitchTenantDTO backToPlatform = new SwitchTenantDTO();
        backToPlatform.setTenantId(PLATFORM_TENANT_ID);
        R<SwitchTenantVO> switchBack = controller.switchTenant(backToPlatform, req, resp);
        assertTrue(switchBack.isSuccess());
        assertEquals(PLATFORM_TENANT_ID, switchBack.getData().getTenantId());
        assertEquals(PLATFORM_TENANT_ID, createdPrincipal.get().getOwnerTenantId());
    }

    private SysMenuServiceImpl buildMenuService() throws Exception {
        List<SysMenu> allMenus = List.of(
                buildMenu(6L, 0L, "系统治理", "M", null),
                buildMenu(600L, 6L, "组织与用户", "C", "system:user:list"),
                buildMenu(605L, 6L, "租户管理", "C", "system:tenant:list"),
                buildMenu(1970L, 6L, "租户套餐", "C", "system:tenant-package:list"),
                buildMenu(1973L, 6L, "动态数据源", "C", "system:data-source:list"),
                buildMenu(1987L, 6L, "第三方应用客户端", "C", "system:oauth2:client:list"),
                buildMenu(800L, 0L, "客户管理", "C", "crm:customer:list"));

        List<SysMenu> platformOnlyMenus = List.of(
                buildMenu(6L, 0L, "系统治理", "M", null),
                buildMenu(600L, 6L, "组织与用户", "C", "system:user:list"),
                buildMenu(605L, 6L, "租户管理", "C", "system:tenant:list"),
                buildMenu(1970L, 6L, "租户套餐", "C", "system:tenant-package:list"),
                buildMenu(1973L, 6L, "动态数据源", "C", "system:data-source:list"),
                buildMenu(1987L, 6L, "第三方应用客户端", "C", "system:oauth2:client:list"));

        SysMenuMapper menuMapper = (SysMenuMapper) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{SysMenuMapper.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("selectActiveAdminMenuTree".equals(name) || "selectMenuListByFilter".equals(name)) {
                        return allMenus;
                    }
                    if ("selectMenuTreeByUserId".equals(name)) {
                        Long uid = (Long) args[0];
                        return PLATFORM_ADMIN_USER_ID.equals(uid) ? platformOnlyMenus : allMenus;
                    }
                    return new ArrayList<>();
                });

        CurrentPermissionService currentPermissions = new CurrentPermissionService(
                tenantId -> new TenantPermissionPolicy.Entitlement(null, null, 0, Set.of(), Set.of()));

        SysMenuServiceImpl service = new SysMenuServiceImpl();
        injectField(service, "menuMapper", menuMapper);
        injectField(service, "currentPermissions", currentPermissions);
        injectField(service, "platformAccessProperties", platformProperties);
        return service;
    }

    private void injectField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private SysMenu buildMenu(Long id, Long parentId, String name, String type, String perms) {
        SysMenu menu = new SysMenu();
        menu.setMenuId(id);
        menu.setParentId(parentId);
        menu.setMenuName(name);
        menu.setMenuType(type);
        menu.setPerms(perms);
        menu.setStatus("0");
        menu.setVisible("0");
        menu.setOrderNum(1);
        return menu;
    }

    private SysUser buildUser(Long userId, Long tenantId, String userName) {
        SysUser user = new SysUser();
        user.setUserId(userId);
        user.setTenantId(tenantId);
        user.setUserName(userName);
        user.setNickName(userName);
        user.setStatus("0");
        user.setDeleted(0);
        user.setVersion(1);
        return user;
    }

    private SysTenant buildTenant(Long tenantId, String code, String name) {
        SysTenant tenant = new SysTenant();
        tenant.setTenantId(tenantId);
        tenant.setTenantCode(code);
        tenant.setTenantName(name);
        tenant.setStatus("0");
        tenant.setDeleted(0);
        return tenant;
    }

    private Set<Long> collectMenuIds(List<SysMenuTreeVO> tree) {
        Set<Long> ids = new LinkedHashSet<>();
        if (tree == null) {
            return ids;
        }
        for (SysMenuTreeVO node : tree) {
            ids.add(node.getMenuId());
            ids.addAll(collectMenuIds(node.getChildren()));
        }
        return ids;
    }

    private HttpServletRequest mockRequest(String authHeader) {
        return (HttpServletRequest) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("getHeader".equals(name)) {
                        return "Authorization".equalsIgnoreCase(String.valueOf(args[0])) ? authHeader : null;
                    }
                    if ("getCookies".equals(name)) {
                        return new Cookie[0];
                    }
                    if ("isSecure".equals(name)) {
                        return false;
                    }
                    return null;
                });
    }

    private HttpServletResponse mockResponse() {
        return (HttpServletResponse) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{HttpServletResponse.class},
                (proxy, method, args) -> null);
    }
}
