package com.cloudflow.auth.saas;

import com.cloudflow.auth.domain.SysDept;
import com.cloudflow.auth.domain.SysDictData;
import com.cloudflow.auth.domain.SysDictType;
import com.cloudflow.auth.domain.SysRole;
import com.cloudflow.auth.domain.SysTenant;
import com.cloudflow.auth.domain.SysTenantPackage;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.mapper.AuthSessionMapper;
import com.cloudflow.auth.mapper.SysDeptMapper;
import com.cloudflow.auth.mapper.SysDictDataMapper;
import com.cloudflow.auth.mapper.SysDictTypeMapper;
import com.cloudflow.auth.mapper.SysRoleMapper;
import com.cloudflow.auth.mapper.SysRoleMenuMapper;
import com.cloudflow.auth.mapper.SysUserMapper;
import com.cloudflow.auth.mapper.SysUserRoleMapper;
import com.cloudflow.auth.saas.service.TenantUsageMeteringService;
import com.cloudflow.auth.service.PasswordService;
import com.cloudflow.auth.tenantpackage.TenantOnboardingProvisioner;
import com.cloudflow.auth.tenantpackage.TenantProvisionResultVO;
import com.cloudflow.common.core.feature.FeatureFlagEvaluator;
import com.cloudflow.common.core.feature.FeatureFlagSnapshot;
import com.cloudflow.common.redis.metering.TenantUsageRecorder;
import com.cloudflow.common.security.oauth2.OAuthPaths;
import com.cloudflow.common.security.oauth2.OAuthScope;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Phase3Track1SaasOpenApiTest {

    @SuppressWarnings("unchecked")
    private static <T> T stub(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }

    @Test
    void featureFlagEvaluatorRespectsFourLevelPriorityAndStableRollout() {
        FeatureFlagSnapshot.FlagRule rule = new FeatureFlagSnapshot.FlagRule(
                "v2.crm.cpq", false, 0, List.of("ENTERPRISE"), "ACTIVE");

        assertFalse(FeatureFlagEvaluator.evaluate(rule, 100001L, "ENTERPRISE", "DENY"));
        assertTrue(FeatureFlagEvaluator.evaluate(rule, 100002L, "FREE", "ALLOW"));
        assertTrue(FeatureFlagEvaluator.evaluate(rule, 100003L, "ENTERPRISE", null));
        assertFalse(FeatureFlagEvaluator.evaluate(rule, 100003L, "STARTER", null));

        int bucket = FeatureFlagEvaluator.stableBucket("v2.crm.cpq", 100088L);
        FeatureFlagSnapshot.FlagRule rolloutBelow = new FeatureFlagSnapshot.FlagRule(
                "v2.crm.cpq", false, bucket, List.of(), "ACTIVE");
        FeatureFlagSnapshot.FlagRule rolloutAbove = new FeatureFlagSnapshot.FlagRule(
                "v2.crm.cpq", false, bucket + 1, List.of(), "ACTIVE");
        assertFalse(FeatureFlagEvaluator.evaluate(rolloutBelow, 100088L, "FREE", null));
        assertTrue(FeatureFlagEvaluator.evaluate(rolloutAbove, 100088L, "FREE", null));

        FeatureFlagSnapshot.FlagRule archived = new FeatureFlagSnapshot.FlagRule(
                "v2.crm.cpq", true, 100, List.of("ENTERPRISE"), "ARCHIVED");
        assertFalse(FeatureFlagEvaluator.evaluate(archived, 100001L, "ENTERPRISE", "ALLOW"));
    }

    @Test
    void tenantOnboardingProvisionerBootstrapsDeptRoleAdminAndDicts() {
        AtomicInteger roleMenuInserts = new AtomicInteger();
        AtomicInteger userRoleInserts = new AtomicInteger();
        AtomicInteger dictTypeCalls = new AtomicInteger();

        SysDeptMapper deptMapper = stub(SysDeptMapper.class, (proxy, method, args) -> {
            if ("selectActiveByTenant".equals(method.getName())) return List.of();
            if ("insert".equals(method.getName())) {
                ((SysDept) args[0]).setDeptId(701L);
                return 1;
            }
            return null;
        });
        SysRoleMapper roleMapper = stub(SysRoleMapper.class, (proxy, method, args) -> {
            if ("selectOneByRoleKey".equals(method.getName())) return null;
            if ("insert".equals(method.getName())) {
                ((SysRole) args[0]).setRoleId(801L);
                return 1;
            }
            return null;
        });
        SysRoleMenuMapper roleMenuMapper = stub(SysRoleMenuMapper.class, (proxy, method, args) -> {
            if ("selectMenuIdsByRoleId".equals(method.getName())) return List.of();
            if ("insert".equals(method.getName())) {
                roleMenuInserts.incrementAndGet();
                return 1;
            }
            return null;
        });
        SysUserMapper userMapper = stub(SysUserMapper.class, (proxy, method, args) -> {
            if ("insert".equals(method.getName())) {
                ((SysUser) args[0]).setUserId(901L);
                return 1;
            }
            return null;
        });
        SysUserRoleMapper userRoleMapper = stub(SysUserRoleMapper.class, (proxy, method, args) -> {
            if ("insert".equals(method.getName())) {
                userRoleInserts.incrementAndGet();
                return 1;
            }
            return null;
        });
        AuthSessionMapper authSessionMapper = stub(AuthSessionMapper.class, (proxy, method, args) -> null);

        SysDictType tplType = new SysDictType();
        tplType.setDictName("性别");
        tplType.setDictType("sys_user_sex");
        tplType.setStatus("0");
        SysDictData tplData = new SysDictData();
        tplData.setDictType("sys_user_sex");
        tplData.setDictLabel("男");
        tplData.setDictValue("0");
        tplData.setDictSort(1);
        tplData.setStatus("0");

        SysDictTypeMapper dictTypeMapper = stub(SysDictTypeMapper.class, (proxy, method, args) -> {
            if ("selectActiveAll".equals(method.getName())) {
                return dictTypeCalls.getAndIncrement() == 0 ? List.of() : List.of(tplType);
            }
            if ("insert".equals(method.getName())) return 1;
            return null;
        });
        SysDictDataMapper dictDataMapper = stub(SysDictDataMapper.class, (proxy, method, args) -> {
            if ("selectAllActiveOrderByTypeAndSort".equals(method.getName())) return List.of(tplData);
            if ("insert".equals(method.getName())) return 1;
            return null;
        });

        TenantOnboardingProvisioner provisioner = new TenantOnboardingProvisioner(
                deptMapper, roleMapper, roleMenuMapper, userMapper, userRoleMapper,
                authSessionMapper, dictTypeMapper, dictDataMapper, new PasswordService(), new ObjectMapper());

        SysTenant tenant = new SysTenant();
        tenant.setTenantId(200001L);
        tenant.setTenantCode("acme");
        tenant.setTenantName("阿克米科技");
        tenant.setContactName("李总");
        tenant.setEffectiveMenuIds("[100,101,102]");

        TenantProvisionResultVO res = provisioner.provision(tenant, "1");
        assertEquals(200001L, res.tenantId());
        assertEquals(701L, res.rootDeptId());
        assertEquals(801L, res.adminRoleId());
        assertEquals(901L, res.adminUserId());
        assertEquals("admin", res.adminUsername());
        assertNotNull(res.initialPasswordOneTime());
        assertEquals(12, res.initialPasswordOneTime().length());
        assertEquals(3, res.menusBoundCount());
        assertEquals(1, res.dictTypesCloned());
        assertEquals(1, res.dictDataCloned());
        assertFalse(res.alreadyProvisioned());
        assertEquals(3, roleMenuInserts.get());
        assertEquals(1, userRoleInserts.get());
    }

    @Test
    void usageMeteringThresholdAndQuotaPolicyWorkCorrectly() {
        assertEquals(0, TenantUsageMeteringService.detectThreshold(79, 100));
        assertEquals(80, TenantUsageMeteringService.detectThreshold(80, 100));
        assertEquals(95, TenantUsageMeteringService.detectThreshold(96, 100));
        assertEquals(100, TenantUsageMeteringService.detectThreshold(100, 100));

        TenantUsageMeteringService.QuotaDecision hardBlocked = TenantUsageMeteringService.evaluateQuotaDecision(
                105, new TenantUsageMeteringService.QuotaRule(100, TenantUsageMeteringService.POLICY_HARD_BLOCK));
        assertFalse(hardBlocked.allowed());
        assertEquals(100, hardBlocked.thresholdLevel());

        TenantUsageMeteringService.QuotaDecision warnOnly = TenantUsageMeteringService.evaluateQuotaDecision(
                120, new TenantUsageMeteringService.QuotaRule(100, TenantUsageMeteringService.POLICY_WARN_ONLY));
        assertTrue(warnOnly.allowed());

        TenantUsageMeteringService svc = new TenantUsageMeteringService(null, null, null, new ObjectMapper());
        SysTenant t = new SysTenant();
        t.setUserLimit(50);
        t.setStorageLimit(2048L);
        SysTenantPackage pkg = new SysTenantPackage();
        pkg.setQuotaConfigJson("{\"OPEN_API_CALLS\":{\"limit\":5000,\"policy\":\"HARD_BLOCK\"}}");
        Map<String, TenantUsageMeteringService.QuotaRule> rules = svc.resolveQuotaRules(t, pkg);
        assertEquals(50L, rules.get(TenantUsageRecorder.METRIC_ACTIVE_USERS).limit());
        assertEquals(5000L, rules.get(TenantUsageRecorder.METRIC_OPEN_API_CALLS).limit());
        assertEquals("HARD_BLOCK", rules.get(TenantUsageRecorder.METRIC_OPEN_API_CALLS).overagePolicy());
    }

    @Test
    void openApiPathsAndScopesCoverCrossModuleReadWriteEndpoints() {
        assertTrue(OAuthPaths.resource("POST", "/oauth2/api/crm/customer"));
        assertEquals("crm.customer.write", OAuthPaths.scope("POST", "/oauth2/api/crm/customer"));
        assertTrue(OAuthPaths.resource("POST", "/oauth2/api/crm/lead"));
        assertEquals("crm.lead.write", OAuthPaths.scope("POST", "/oauth2/api/crm/lead"));
        assertTrue(OAuthPaths.resource("GET", "/oauth2/api/oa/contract"));
        assertEquals("oa.contract.read", OAuthPaths.scope("GET", "/oauth2/api/oa/contract"));
        assertTrue(OAuthPaths.resource("POST", "/oauth2/api/oa/expense"));
        assertEquals("oa.expense.write", OAuthPaths.scope("POST", "/oauth2/api/oa/expense"));
        assertTrue(OAuthPaths.resource("GET", "/oauth2/api/hr/employee"));
        assertEquals("hr.employee.read", OAuthPaths.scope("GET", "/oauth2/api/hr/employee"));
        assertFalse(OAuthPaths.resource("DELETE", "/oauth2/api/crm/customer"));
        assertEquals(9, OAuthScope.values().length);
    }
}
