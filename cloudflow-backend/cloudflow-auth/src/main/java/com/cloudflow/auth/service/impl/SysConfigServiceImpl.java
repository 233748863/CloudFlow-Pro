package com.cloudflow.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.auth.domain.SysConfig;
import com.cloudflow.auth.domain.vo.SysConfigVO;
import com.cloudflow.auth.mapper.SysConfigMapper;
import com.cloudflow.auth.service.ISysConfigService;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.redis.config.SysConfigChangeEvent;
import com.cloudflow.common.redis.config.SysConfigChangePublisher;
import com.cloudflow.common.redis.core.SysConfigHelper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 系统参数配置 Service 实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysConfigServiceImpl extends ServiceImpl<SysConfigMapper, SysConfig> implements ISysConfigService {

    private final SysConfigHelper sysConfigHelper;
    private final SysConfigChangePublisher sysConfigChangePublisher;

    private static final String SCOPE_GLOBAL = "0";

    @PostConstruct
    public void init() {
        loadConfigToRedis();
    }

    public void loadConfigToRedis() {
        List<SysConfig> configList = this.list();
        int globalCount = 0;
        int tenantCount = 0;
        for (SysConfig config : configList) {
            String scope = config.getConfigScope();
            if (SCOPE_GLOBAL.equals(scope)) {
                sysConfigHelper.setGlobalCache(config.getConfigKey(), config.getConfigValue());
                globalCount++;
            } else {
                sysConfigHelper.setTenantCache(
                        config.getTenantId(),
                        config.getConfigKey(),
                        config.getConfigValue()
                );
                tenantCount++;
            }
        }
        log.info("系统参数配置缓存预热完成，全局配置 {} 条，租户配置 {} 条", globalCount, tenantCount);
    }

    @Override
    public PageResult<SysConfigVO> selectConfigPage(String configName, String configKey, String configType, PageQuery pageQuery) {
        PageQuery effective = pageQuery == null ? new PageQuery() : pageQuery;
        Page<SysConfig> page = new Page<>(effective.getPageNum(), effective.getPageSize());
        Page<SysConfig> result = this.baseMapper.selectConfigPage(page, configName, configKey, configType);
        List<SysConfigVO> items = result.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        return PageResult.of(items, result.getTotal(), effective.getPageNum(), effective.getPageSize());
    }

    @Override
    public SysConfigVO selectConfigDetailVO(Long configId) {
        SysConfig config = this.getById(configId);
        return config == null ? null : toVO(config);
    }

    @Override
    public String selectConfigByKey(String configKey) {
        String cachedValue = sysConfigHelper.getConfigValue(configKey);
        if (cachedValue != null) {
            return cachedValue;
        }
        LambdaQueryWrapper<SysConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysConfig::getConfigKey, configKey);
        SysConfig config = this.getOne(wrapper);
        if (config != null) {
            setCacheByScope(config);
            return config.getConfigValue();
        }
        return null;
    }

    @Override
    public boolean checkConfigKeyUnique(SysConfig config) {
        SysConfig persisted = config.getConfigId() == null ? null : this.getById(config.getConfigId());
        if (config.getConfigId() != null && persisted == null) {
            return false;
        }
        Long tenantId = persisted == null ? UserContext.getTenantId() : persisted.getTenantId();
        if (tenantId == null || config.getTenantId() != null && !tenantId.equals(config.getTenantId())) {
            return false;
        }
        config.setTenantId(tenantId);
        LambdaQueryWrapper<SysConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysConfig::getConfigKey, config.getConfigKey()).eq(SysConfig::getTenantId, tenantId);
        if (config.getConfigId() != null) {
            wrapper.ne(SysConfig::getConfigId, config.getConfigId());
        }
        return this.count(wrapper) == 0;
    }

    @Override
    public boolean save(SysConfig entity) {
        boolean result = super.save(entity);
        if (result) {
            setCacheByScope(entity);
            publishChange(entity, "SAVE");
        }
        return result;
    }

    @Override
    public boolean updateById(SysConfig entity) {
        if (entity.getConfigId() != null) {
            SysConfig oldConfig = this.getById(entity.getConfigId());
            if (oldConfig != null) {
                boolean keyChanged = !oldConfig.getConfigKey().equals(entity.getConfigKey());
                boolean scopeChanged = !String.valueOf(oldConfig.getConfigScope())
                        .equals(String.valueOf(entity.getConfigScope()));
                if (keyChanged || scopeChanged) {
                    removeCacheByScope(oldConfig);
                }
            }
        }
        boolean result = super.updateById(entity);
        if (result) {
            setCacheByScope(entity);
            publishChange(entity, "UPDATE");
        }
        return result;
    }

    @Override
    @Audit(name = "删除系统配置", highRisk = true)
    public boolean removeById(java.io.Serializable id) {
        SysConfig config = this.getById(id);
        boolean result = super.removeById(id);
        if (result && config != null) {
            removeCacheByScope(config);
            publishChange(config, "DELETE");
        }
        return result;
    }

    private void setCacheByScope(SysConfig config) {
        String scope = config.getConfigScope() != null ? config.getConfigScope() : "1";
        sysConfigHelper.setConfigCache(config.getConfigKey(), config.getConfigValue(), scope);
    }

    private void removeCacheByScope(SysConfig config) {
        String scope = config.getConfigScope() != null ? config.getConfigScope() : "1";
        sysConfigHelper.removeConfigCache(config.getConfigKey(), scope);
    }

    private void publishChange(SysConfig config, String operation) {
        if (config == null) {
            return;
        }
        sysConfigChangePublisher.publish(new SysConfigChangeEvent(
                config.getConfigKey(),
                config.getConfigScope(),
                config.getTenantId(),
                operation
        ));
    }

    private SysConfigVO toVO(SysConfig config) {
        SysConfigVO vo = new SysConfigVO();
        vo.setConfigId(config.getConfigId());
        vo.setConfigName(config.getConfigName());
        vo.setConfigKey(config.getConfigKey());
        vo.setConfigValue(config.getConfigValue());
        vo.setConfigType(config.getConfigType());
        vo.setConfigScope(config.getConfigScope());
        vo.setCreateBy(config.getCreateBy());
        vo.setCreateTime(config.getCreateTime());
        vo.setUpdateBy(config.getUpdateBy());
        vo.setUpdateTime(config.getUpdateTime());
        vo.setRemark(config.getRemark());
        return vo;
    }
}
