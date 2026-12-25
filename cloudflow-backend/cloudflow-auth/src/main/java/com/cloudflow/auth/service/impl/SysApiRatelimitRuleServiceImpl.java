package com.cloudflow.auth.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysApiRatelimitRule;
import com.cloudflow.auth.domain.dto.SysApiRatelimitRuleSaveDTO;
import com.cloudflow.auth.domain.vo.SysApiRatelimitRuleVO;
import com.cloudflow.auth.mapper.SysApiRatelimitRuleMapper;
import com.cloudflow.auth.service.ISysApiRatelimitRuleService;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * API 动态限流规则服务实现（按 tenantId:ruleId 增量同步 Redis Hash，杜绝跨租户清空）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysApiRatelimitRuleServiceImpl implements ISysApiRatelimitRuleService {

    public static final String REDIS_HASH_KEY = "cloudflow:ratelimit:rules:active";
    public static final String REDIS_CHANNEL = "cloudflow:ratelimit:rules";
    public static final String RELOAD_MESSAGE = "RELOAD";

    private final SysApiRatelimitRuleMapper ruleMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    @PostConstruct
    public void initOnStartup() {
        try {
            publishAllTenantsOnStartup();
        } catch (Exception e) {
            log.warn("启动期发布 API 限流规则到 Redis 失败，等待手动触发", e);
        }
    }

    @Override
    public PageResult<SysApiRatelimitRuleVO> page(String keyword, String status, String dimension,
                                                  Integer pageNum, Integer pageSize) {
        int safePage = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int safeSize = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
        Page<SysApiRatelimitRule> page = ruleMapper.selectRulePage(new Page<>(safePage, safeSize), keyword, status, dimension);
        return new PageResult<>(page.getRecords().stream().map(this::toVO).toList(), page.getTotal(), safePage, safeSize);
    }

    @Override
    public SysApiRatelimitRuleVO getById(Long id) {
        if (id == null) {
            return null;
        }
        SysApiRatelimitRule entity = ruleMapper.selectById(id);
        return entity == null ? null : toVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(SysApiRatelimitRuleSaveDTO dto) {
        SysApiRatelimitRule rule = toEntity(dto);
        validate(rule);
        rule.setDeleted(0);
        rule.setCreateBy(UserContext.getUserName());
        rule.setUpdateBy(UserContext.getUserName());
        int inserted = ruleMapper.insert(rule);
        if (inserted > 0) {
            syncSingleRule(rule);
        }
        return inserted > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(SysApiRatelimitRuleSaveDTO dto) {
        if (dto == null || dto.getId() == null) {
            throw new IllegalArgumentException("ID 必填");
        }
        SysApiRatelimitRule exist = ruleMapper.selectById(dto.getId());
        if (exist == null) {
            throw new IllegalArgumentException("规则不存在");
        }
        BeanUtils.copyProperties(dto, exist, "id", "tenantId", "deleted", "createBy", "createTime");
        validate(exist);
        exist.setUpdateBy(UserContext.getUserName());
        exist.setUpdateTime(LocalDateTime.now());
        int updated = ruleMapper.updateById(exist);
        if (updated > 0) {
            syncSingleRule(exist);
        }
        return updated > 0;
    }

    @Override
    @Audit(name = "删除API限流规则", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public boolean remove(Long id) {
        if (id == null) {
            return false;
        }
        SysApiRatelimitRule exist = ruleMapper.selectById(id);
        if (exist == null) {
            return false;
        }
        exist.setDeleted(1);
        exist.setUpdateBy(UserContext.getUserName());
        exist.setUpdateTime(LocalDateTime.now());
        int updated = ruleMapper.updateById(exist);
        if (updated > 0) {
            removeRuleFromGateway(exist.getTenantId(), exist.getId());
        }
        return updated > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleStatus(Long id, String status) {
        if (id == null || !StringUtils.hasText(status)) {
            return false;
        }
        SysApiRatelimitRule exist = ruleMapper.selectById(id);
        if (exist == null) {
            return false;
        }
        exist.setStatus(status);
        exist.setUpdateBy(UserContext.getUserName());
        exist.setUpdateTime(LocalDateTime.now());
        int updated = ruleMapper.updateById(exist);
        if (updated > 0) {
            syncSingleRule(exist);
        }
        return updated > 0;
    }

    @Override
    public List<SysApiRatelimitRuleVO> listActive() {
        return ruleMapper.selectActiveList().stream()
                .map(this::toVO)
                .toList();
    }

    @Override
    public void publishAllToGateway() {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null) {
            publishAllTenantsOnStartup();
            return;
        }
        try {
            String prefix = tenantId + ":";
            Set<Object> existingFields = stringRedisTemplate.opsForHash().keys(REDIS_HASH_KEY);
            List<Object> staleFields = new ArrayList<>();
            for (Object field : existingFields) {
                if (String.valueOf(field).startsWith(prefix)) {
                    staleFields.add(field);
                }
            }
            if (!staleFields.isEmpty()) {
                stringRedisTemplate.opsForHash().delete(REDIS_HASH_KEY, staleFields.toArray());
            }
            List<SysApiRatelimitRule> active = ruleMapper.selectActiveList();
            for (SysApiRatelimitRule rule : active) {
                String json = objectMapper.writeValueAsString(rule);
                stringRedisTemplate.opsForHash().put(REDIS_HASH_KEY, hashField(rule.getTenantId(), rule.getId()), json);
            }
            stringRedisTemplate.convertAndSend(REDIS_CHANNEL, RELOAD_MESSAGE);
            log.info("租户 {} API 限流规则已增量刷新到网关，规则数={}", tenantId, active.size());
        } catch (Exception e) {
            log.error("发布 API 限流规则失败", e);
        }
    }

    private void publishAllTenantsOnStartup() {
        try {
            List<SysApiRatelimitRule> active = ruleMapper.selectAllActiveAcrossTenants();
            for (SysApiRatelimitRule rule : active) {
                String json = objectMapper.writeValueAsString(rule);
                stringRedisTemplate.opsForHash().put(REDIS_HASH_KEY, hashField(rule.getTenantId(), rule.getId()), json);
            }
            stringRedisTemplate.convertAndSend(REDIS_CHANNEL, RELOAD_MESSAGE);
            log.info("启动期全量 API 限流规则已发布到 Redis，规则数={}", active.size());
        } catch (Exception e) {
            log.error("启动期发布 API 限流规则失败", e);
        }
    }

    private void syncSingleRule(SysApiRatelimitRule rule) {
        try {
            String field = hashField(rule.getTenantId(), rule.getId());
            boolean active = Integer.valueOf(0).equals(rule.getDeleted())
                    && "ACTIVE".equalsIgnoreCase(rule.getStatus());
            if (active) {
                String json = objectMapper.writeValueAsString(rule);
                stringRedisTemplate.opsForHash().put(REDIS_HASH_KEY, field, json);
            } else {
                stringRedisTemplate.opsForHash().delete(REDIS_HASH_KEY, field);
            }
            stringRedisTemplate.convertAndSend(REDIS_CHANNEL, RELOAD_MESSAGE);
        } catch (Exception e) {
            log.error("增量同步单条 API 限流规则失败: id={}", rule.getId(), e);
        }
    }

    private void removeRuleFromGateway(Long tenantId, Long ruleId) {
        try {
            stringRedisTemplate.opsForHash().delete(REDIS_HASH_KEY, hashField(tenantId, ruleId));
            stringRedisTemplate.convertAndSend(REDIS_CHANNEL, RELOAD_MESSAGE);
        } catch (Exception e) {
            log.error("从网关移除 API 限流规则失败: id={}", ruleId, e);
        }
    }

    private String hashField(Long tenantId, Long ruleId) {
        long safeTenant = tenantId != null ? tenantId : 100000L;
        return safeTenant + ":" + ruleId;
    }

    private void validate(SysApiRatelimitRule rule) {
        if (rule == null) {
            throw new IllegalArgumentException("规则不能为空");
        }
        if (!StringUtils.hasText(rule.getRuleCode()) || !StringUtils.hasText(rule.getRuleName())) {
            throw new IllegalArgumentException("规则编码与名称必填");
        }
        if (!StringUtils.hasText(rule.getPathPattern())) {
            throw new IllegalArgumentException("路径模板必填");
        }
        if (rule.getRps() == null || rule.getRps() <= 0) {
            throw new IllegalArgumentException("限流次数必须 > 0");
        }
        if (rule.getWindowSeconds() == null || rule.getWindowSeconds() <= 0) {
            rule.setWindowSeconds(1);
        }
        if (rule.getTenantId() == null) {
            rule.setTenantId(UserContext.getTenantId() != null ? UserContext.getTenantId() : 100000L);
        }
        if (!StringUtils.hasText(rule.getDimension())) {
            rule.setDimension("IP");
        }
        if (!StringUtils.hasText(rule.getStatus())) {
            rule.setStatus("ACTIVE");
        }
        if (rule.getPriority() == null) {
            rule.setPriority(100);
        }
        if (!StringUtils.hasText(rule.getHttpMethod())) {
            rule.setHttpMethod("ALL");
        }
        if (!StringUtils.hasText(rule.getRejectStrategy())) {
            rule.setRejectStrategy("REJECT");
        }
    }

    private SysApiRatelimitRule toEntity(SysApiRatelimitRuleSaveDTO dto) {
        SysApiRatelimitRule entity = new SysApiRatelimitRule();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    private SysApiRatelimitRuleVO toVO(SysApiRatelimitRule entity) {
        SysApiRatelimitRuleVO vo = new SysApiRatelimitRuleVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
