package com.cloudflow.common.workflow.callback.registry;

import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 业务类型权威注册中心（v2.1 支持主编码与历史别名双向 O(1) 归一化查找）。
 */
@Component
public class BusinessTypeRegistry {

    private final Map<String, BusinessTypeDef> registry = new ConcurrentHashMap<>();
    private final Map<String, String> aliasIndex = new ConcurrentHashMap<>();

    public void register(BusinessTypeDef def) {
        Objects.requireNonNull(def, "BusinessTypeDef 不能为空");
        Objects.requireNonNull(def.getCode(), "BusinessTypeDef.code 不能为空");
        Objects.requireNonNull(def.getModule(), "BusinessTypeDef.module 不能为空");
        Objects.requireNonNull(def.getBusinessTable(), "BusinessTypeDef.businessTable 不能为空");
        String canonical = def.getCode().trim();
        registry.put(canonical, def);
        aliasIndex.put(canonical.toUpperCase(Locale.ROOT), canonical);
        if (def.getAliases() != null) {
            for (String alias : def.getAliases()) {
                if (alias != null && !alias.isBlank()) {
                    aliasIndex.put(alias.trim().toUpperCase(Locale.ROOT), canonical);
                }
            }
        }
    }

    @Nullable
    public BusinessTypeDef get(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        BusinessTypeDef exact = registry.get(code);
        if (exact != null) {
            return exact;
        }
        String canonical = aliasIndex.get(code.trim().toUpperCase(Locale.ROOT));
        return canonical != null ? registry.get(canonical) : null;
    }

    public String canonicalCode(String code) {
        BusinessTypeDef def = get(code);
        return def != null ? def.getCode() : code;
    }

    public Optional<BusinessTypeDef> find(String code) {
        return Optional.ofNullable(get(code));
    }

    public boolean contains(String code) {
        return get(code) != null;
    }

    public Collection<BusinessTypeDef> all() {
        return Collections.unmodifiableCollection(registry.values());
    }

    public List<BusinessTypeDef> listByModule(String module) {
        if (module == null) {
            return Collections.emptyList();
        }
        return registry.values().stream()
                .filter(d -> module.equalsIgnoreCase(d.getModule()))
                .collect(Collectors.toList());
    }

    public int size() {
        return registry.size();
    }
}
