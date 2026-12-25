package com.cloudflow.common.tenant.entitlement;

import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.permission.TenantFeatureRegistry;
import com.cloudflow.common.core.permission.TenantPermissionPolicy;
import com.cloudflow.common.tenant.TenantBroker;
import com.cloudflow.common.tenant.entitlement.mapper.TenantEntitlementMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 租户套餐权限策略服务（带 Redis 缓存 {@code tenant:entitlement:{tenantId}}，消除每次鉴权直查数据库）。
 */
public final class TenantPermissionPolicyService implements TenantPermissionPolicy {
    private static final Logger log = LoggerFactory.getLogger(TenantPermissionPolicyService.class);
    public static final String CACHE_KEY_PREFIX = "tenant:entitlement:";
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);
    public static final Map<Long, String> ACCOUNT_OPERATIONS = TenantFeatureRegistry.ACCOUNT_OPERATIONS;
    private static final Pattern IDS = Pattern.compile("\\[\\s*(?:[1-9][0-9]*(?:\\s*,\\s*[1-9][0-9]*)*)?\\s*]");
    private static final Pattern PERMISSION = Pattern.compile("(?:system|workflow|oa|crm|hr):[a-zA-Z0-9-]+(?::[a-zA-Z0-9-]+)+");

    private final TenantEntitlementMapper mapper;
    private final TransactionTemplate reads;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public TenantPermissionPolicyService(TenantEntitlementMapper mapper, PlatformTransactionManager transactionManager) {
        this(mapper, transactionManager, null, new ObjectMapper());
    }

    public TenantPermissionPolicyService(TenantEntitlementMapper mapper,
                                         PlatformTransactionManager transactionManager,
                                         StringRedisTemplate redisTemplate,
                                         ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.reads = new TransactionTemplate(transactionManager);
        this.reads.setReadOnly(true);
        this.reads.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.reads.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    @Override
    public Entitlement current(Long tenantId) {
        if (tenantId == null || tenantId <= 0) {
            throw unavailable();
        }
        Entitlement cached = readCache(tenantId);
        if (cached != null) {
            return cached;
        }
        try {
            Entitlement loaded = TenantBroker.applyWithoutTenant(ignored -> reads.execute(status -> load(tenantId)));
            writeCache(tenantId, loaded);
            return loaded;
        } catch (ServiceException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw unavailable();
        }
    }

    @Override
    public void evict(Long tenantId) {
        if (redisTemplate == null || tenantId == null || tenantId <= 0) {
            return;
        }
        try {
            redisTemplate.delete(CACHE_KEY_PREFIX + tenantId);
        } catch (Exception ex) {
            log.warn("失效租户套餐权限缓存失败 tenantId={} err={}", tenantId, ex.getMessage());
        }
    }

    @Override
    public void evictAll() {
        if (redisTemplate == null) {
            return;
        }
        try {
            Set<String> keys = new LinkedHashSet<>();
            redisTemplate.execute((RedisCallback<Void>) connection -> {
                ScanOptions options = ScanOptions.scanOptions().match(CACHE_KEY_PREFIX + "*").count(200).build();
                try (Cursor<byte[]> cursor = connection.keyCommands().scan(options)) {
                    while (cursor.hasNext()) {
                        keys.add(new String(cursor.next(), StandardCharsets.UTF_8));
                    }
                }
                return null;
            });
            if (!keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        } catch (Exception ex) {
            log.warn("批量失效租户套餐权限缓存失败 err={}", ex.getMessage());
        }
    }

    private Entitlement readCache(Long tenantId) {
        if (redisTemplate == null) {
            return null;
        }
        try {
            String json = redisTemplate.opsForValue().get(CACHE_KEY_PREFIX + tenantId);
            if (json == null || json.isBlank()) {
                return null;
            }
            CachedEntitlement dto = objectMapper.readValue(json, CachedEntitlement.class);
            if (dto == null) {
                return null;
            }
            Set<Long> menuIds = dto.menuIds == null ? Set.of() : new TreeSet<>(dto.menuIds);
            Set<String> permissions = dto.permissions == null ? Set.of() : new TreeSet<>(dto.permissions);
            return new Entitlement(dto.packageId, dto.packageVersion, dto.tenantVersion, menuIds, permissions);
        } catch (Exception ex) {
            log.debug("读取租户套餐权限缓存回退数据库 tenantId={} err={}", tenantId, ex.getMessage());
            return null;
        }
    }

    private void writeCache(Long tenantId, Entitlement entitlement) {
        if (redisTemplate == null || entitlement == null) {
            return;
        }
        try {
            CachedEntitlement dto = new CachedEntitlement();
            dto.packageId = entitlement.packageId();
            dto.packageVersion = entitlement.packageVersion();
            dto.tenantVersion = entitlement.tenantVersion();
            dto.menuIds = entitlement.menuIds();
            dto.permissions = entitlement.permissions();
            String json = objectMapper.writeValueAsString(dto);
            redisTemplate.opsForValue().set(CACHE_KEY_PREFIX + tenantId, json, CACHE_TTL);
        } catch (Exception ex) {
            log.debug("写入租户套餐权限缓存失败 tenantId={} err={}", tenantId, ex.getMessage());
        }
    }

    private Entitlement load(long tenantId) {
        TenantEntitlementRow row = mapper.current(tenantId);
        if (row == null || !Long.valueOf(tenantId).equals(row.getTenantId())) {
            throw unavailable();
        }
        if (row.getPackageId() == null) {
            return new Entitlement(null, null, row.getVersion(), Set.of(), Set.of());
        }
        Set<Long> selected = ids(row.getEffectiveMenuIds());
        selected.addAll(ACCOUNT_OPERATIONS.keySet());
        List<TenantEntitlementMenu> menus = mapper.menus(selected);
        Map<Long, TenantEntitlementMenu> indexed = new HashMap<>();
        for (TenantEntitlementMenu menu : menus) {
            if (menu == null || menu.getMenuId() == null || !selected.contains(menu.getMenuId())
                    || indexed.putIfAbsent(menu.getMenuId(), menu) != null) {
                throw unavailable();
            }
            if (menu.getMenuType() == null || !Set.of("M", "C", "F").contains(menu.getMenuType())
                    || menu.getStatus() == null || !Set.of("0", "1").contains(menu.getStatus())) {
                throw unavailable();
            }
            String independent = TenantFeatureRegistry.INDEPENDENT_OPERATIONS.get(menu.getMenuId());
            if (independent != null && (!"F".equals(menu.getMenuType()) || !independent.equals(menu.getPerms()))) {
                throw unavailable();
            }
        }
        if (indexed.size() != selected.size()) {
            throw unavailable();
        }
        for (Map.Entry<Long, String> entry : ACCOUNT_OPERATIONS.entrySet()) {
            TenantEntitlementMenu account = indexed.get(entry.getKey());
            if (!"F".equals(account.getMenuType()) || !"0".equals(account.getStatus()) || !entry.getValue().equals(account.getPerms())) {
                throw unavailable();
            }
        }
        Set<Long> allowed = new TreeSet<>();
        Set<String> permissions = new TreeSet<>();
        for (TenantEntitlementMenu menu : menus) {
            if (!enabled(menu, indexed)) {
                continue;
            }
            allowed.add(menu.getMenuId());
            if (menu.getPerms() == null || menu.getPerms().isBlank()) {
                continue;
            }
            for (String value : menu.getPerms().split(",")) {
                String permission = value.trim();
                if (!PERMISSION.matcher(permission).matches()) {
                    throw unavailable();
                }
                permissions.add(permission);
            }
        }
        return new Entitlement(row.getPackageId(), row.getPackageVersion(), row.getVersion(), allowed, permissions);
    }

    private boolean enabled(TenantEntitlementMenu menu, Map<Long, TenantEntitlementMenu> indexed) {
        if (!"0".equals(menu.getStatus())) {
            return false;
        }
        if (ACCOUNT_OPERATIONS.containsKey(menu.getMenuId())) {
            return true;
        }
        Set<Long> visited = new HashSet<>();
        visited.add(menu.getMenuId());
        TenantEntitlementMenu current = menu;
        boolean page = false;
        while (current.getParentId() == null || current.getParentId() != 0) {
            if (current.getParentId() == null || !visited.add(current.getParentId())) {
                throw unavailable();
            }
            current = indexed.get(current.getParentId());
            if (current == null || !Set.of("M", "C").contains(current.getMenuType())) {
                throw unavailable();
            }
            if (!"0".equals(current.getStatus())) {
                return false;
            }
            page |= "C".equals(current.getMenuType());
        }
        if ("F".equals(menu.getMenuType()) && !page && !TenantFeatureRegistry.INDEPENDENT_OPERATIONS.containsKey(menu.getMenuId())) {
            throw unavailable();
        }
        return true;
    }

    private Set<Long> ids(String value) {
        if (value == null || !IDS.matcher(value.trim()).matches()) {
            throw unavailable();
        }
        String body = value.trim();
        body = body.substring(1, body.length() - 1).trim();
        Set<Long> result = new TreeSet<>();
        if (!body.isEmpty()) {
            for (String item : body.split(",")) {
                if (!result.add(Long.valueOf(item.trim()))) {
                    throw unavailable();
                }
            }
        }
        return result;
    }

    private static ServiceException unavailable() {
        return new ServiceException("租户套餐权限暂不可用，请稍后重试", 503);
    }

    private static final class CachedEntitlement {
        public Long packageId;
        public Integer packageVersion;
        public Integer tenantVersion;
        public Set<Long> menuIds;
        public Set<String> permissions;
    }
}
