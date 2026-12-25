package com.cloudflow.common.redis.core;

import com.cloudflow.common.redis.support.RuntimeContextBridge;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 租户隔离字典缓存读取工具。
 *
 * <p>Redis Key 统一格式：{@code tenant:{tenantId}:dict:{dictType}}，
 * 当当前租户无覆写字典时自动回退至平台共享命名空间 {@code tenant:0:dict:{dictType}}。</p>
 */
@Component
public class SysDictHelper {

    private static final Logger log = LoggerFactory.getLogger(SysDictHelper.class);

    public static final Long PLATFORM_TENANT_ID = 0L;

    @Autowired
    private RedisCache redisCache;

    private final Set<String> emptyHitLogged = ConcurrentHashMap.newKeySet();

    public static String buildDictKey(Long tenantId, String dictType) {
        long resolvedTenantId = tenantId != null && tenantId > 0L ? tenantId : PLATFORM_TENANT_ID;
        return "tenant:" + resolvedTenantId + ":dict:" + dictType;
    }

    public static String buildTenantDictPattern(Long tenantId) {
        long resolvedTenantId = tenantId != null && tenantId > 0L ? tenantId : PLATFORM_TENANT_ID;
        return "tenant:" + resolvedTenantId + ":dict:*";
    }

    @SuppressWarnings("unchecked")
    public List<DictItem> getDictData(String dictType) {
        if (dictType == null || dictType.isEmpty()) {
            return Collections.emptyList();
        }
        Long tenantId = RuntimeContextBridge.getTenantId();
        try {
            String tenantKey = buildDictKey(tenantId, dictType);
            Object cached = redisCache.getCacheObject(tenantKey);
            if (cached instanceof List<?> list && !list.isEmpty()) {
                return (List<DictItem>) list;
            }
            if (tenantId != null && tenantId > 0L) {
                Object platformCached = redisCache.getCacheObject(buildDictKey(PLATFORM_TENANT_ID, dictType));
                if (platformCached instanceof List<?> list && !list.isEmpty()) {
                    return (List<DictItem>) list;
                }
            }
            if (emptyHitLogged.add(tenantKey)) {
                log.info("字典 {} 未命中缓存或为空，调用方将走 fallback", tenantKey);
            }
        } catch (Exception e) {
            log.warn("读取字典 {} 失败，降级为空列表", dictType, e);
        }
        return Collections.emptyList();
    }

    public DictItem findTierByValue(String dictType, BigDecimal value) {
        if (value == null) {
            return null;
        }
        List<DictItem> items = getDictData(dictType);
        DictItem matched = null;
        BigDecimal matchedValue = null;
        for (DictItem item : items) {
            BigDecimal tierValue = item.getValueAsDecimal();
            if (tierValue == null) {
                continue;
            }
            if (value.compareTo(tierValue) <= 0) {
                if (matchedValue == null || tierValue.compareTo(matchedValue) < 0) {
                    matched = item;
                    matchedValue = tierValue;
                }
            }
        }
        return matched;
    }

    public void setDictDataCache(String dictType, List<DictItem> items) {
        setDictDataCache(RuntimeContextBridge.getTenantId(), dictType, items);
    }

    public void setDictDataCache(Long tenantId, String dictType, List<DictItem> items) {
        String key = buildDictKey(tenantId, dictType);
        redisCache.setCacheObject(key, items);
        emptyHitLogged.remove(key);
    }

    public void removeDictDataCache(String dictType) {
        removeDictDataCache(RuntimeContextBridge.getTenantId(), dictType);
    }

    public void removeDictDataCache(Long tenantId, String dictType) {
        String key = buildDictKey(tenantId, dictType);
        redisCache.deleteObject(key);
        emptyHitLogged.remove(key);
    }

    public Set<String> keys(String pattern) {
        Collection<String> keys = redisCache.scanRawKeys(pattern, 5000);
        if (keys == null || keys.isEmpty()) {
            return Collections.emptySet();
        }
        return Set.copyOf(keys);
    }

    public void deleteRawCacheKey(String key) {
        if (key == null || key.isEmpty()) {
            return;
        }
        redisCache.redisTemplate.delete(key);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DictItem {
        private Integer sort;
        private String label;
        private String value;
        private String listClass;
        private String cssClass;

        public DictItem() {
        }

        public DictItem(Integer sort, String label, String value, String listClass, String cssClass) {
            this.sort = sort;
            this.label = label;
            this.value = value;
            this.listClass = listClass;
            this.cssClass = cssClass;
        }

        public Integer getSort() { return sort; }
        public void setSort(Integer sort) { this.sort = sort; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public String getValue() { return value; }
        public void setValue(String value) { this.value = value; }
        public String getListClass() { return listClass; }
        public void setListClass(String listClass) { this.listClass = listClass; }
        public String getCssClass() { return cssClass; }
        public void setCssClass(String cssClass) { this.cssClass = cssClass; }

        @JsonIgnore
        public BigDecimal getValueAsDecimal() {
            if (value == null || value.isEmpty()) {
                return null;
            }
            try {
                return new BigDecimal(value.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }

        @JsonIgnore
        public BigDecimal getListClassAsDecimal() {
            if (listClass == null || listClass.isEmpty()) {
                return null;
            }
            try {
                return new BigDecimal(listClass.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }

        @JsonIgnore
        public BigDecimal getCssClassAsDecimal() {
            if (cssClass == null || cssClass.isEmpty()) {
                return null;
            }
            try {
                return new BigDecimal(cssClass.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof DictItem)) return false;
            DictItem other = (DictItem) o;
            return Objects.equals(value, other.value) && Objects.equals(label, other.label);
        }

        @Override
        public int hashCode() {
            return Objects.hash(label, value);
        }
    }
}
