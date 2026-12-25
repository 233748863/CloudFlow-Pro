package com.cloudflow.auth.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysIpAcl;
import com.cloudflow.auth.domain.dto.SysIpAclSaveDTO;
import com.cloudflow.auth.domain.vo.SysIpAclVO;
import com.cloudflow.auth.mapper.SysIpAclMapper;
import com.cloudflow.auth.service.ISysIpAclService;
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
 * IP 黑白名单服务实现（按 tenantId:ruleId 增量同步 Redis Hash，杜绝跨租户清空）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysIpAclServiceImpl implements ISysIpAclService {

    public static final String REDIS_HASH_KEY = "cloudflow:acl:ip:active";
    public static final String REDIS_CHANNEL = "cloudflow:acl:ip";
    public static final String RELOAD_MESSAGE = "RELOAD";

    private final SysIpAclMapper aclMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    @PostConstruct
    public void initOnStartup() {
        try {
            publishAllTenantsOnStartup();
        } catch (Exception e) {
            log.warn("启动期发布 IP 黑白名单到 Redis 失败，等待手动触发", e);
        }
    }

    @Override
    public PageResult<SysIpAclVO> page(String keyword, String mode, String status,
                                       Integer pageNum, Integer pageSize) {
        int safePage = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int safeSize = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
        Page<SysIpAcl> page = aclMapper.selectAclPage(new Page<>(safePage, safeSize), keyword, mode, status);
        return new PageResult<>(page.getRecords().stream().map(this::toVO).toList(), page.getTotal(), safePage, safeSize);
    }

    @Override
    public SysIpAclVO getById(Long id) {
        if (id == null) {
            return null;
        }
        SysIpAcl entity = aclMapper.selectById(id);
        return entity == null ? null : toVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(SysIpAclSaveDTO dto) {
        SysIpAcl rule = toEntity(dto);
        validate(rule);
        rule.setDeleted(0);
        rule.setCreateBy(UserContext.getUserName());
        rule.setUpdateBy(UserContext.getUserName());
        int inserted = aclMapper.insert(rule);
        if (inserted > 0) {
            syncSingleRule(rule);
        }
        return inserted > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(SysIpAclSaveDTO dto) {
        if (dto == null || dto.getId() == null) {
            throw new IllegalArgumentException("ID 必填");
        }
        SysIpAcl exist = aclMapper.selectById(dto.getId());
        if (exist == null) {
            throw new IllegalArgumentException("规则不存在");
        }
        BeanUtils.copyProperties(dto, exist, "id", "tenantId", "deleted", "createBy", "createTime");
        validate(exist);
        exist.setUpdateBy(UserContext.getUserName());
        exist.setUpdateTime(LocalDateTime.now());
        int updated = aclMapper.updateById(exist);
        if (updated > 0) {
            syncSingleRule(exist);
        }
        return updated > 0;
    }

    @Override
    @Audit(name = "删除IP访问控制规则", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public boolean remove(Long id) {
        if (id == null) {
            return false;
        }
        SysIpAcl exist = aclMapper.selectById(id);
        if (exist == null) {
            return false;
        }
        exist.setDeleted(1);
        exist.setUpdateBy(UserContext.getUserName());
        exist.setUpdateTime(LocalDateTime.now());
        int updated = aclMapper.updateById(exist);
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
        SysIpAcl exist = aclMapper.selectById(id);
        if (exist == null) {
            return false;
        }
        exist.setStatus(status);
        exist.setUpdateBy(UserContext.getUserName());
        exist.setUpdateTime(LocalDateTime.now());
        int updated = aclMapper.updateById(exist);
        if (updated > 0) {
            syncSingleRule(exist);
        }
        return updated > 0;
    }

    @Override
    public List<SysIpAclVO> listActive() {
        return aclMapper.selectActiveList(LocalDateTime.now()).stream()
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
                String key = String.valueOf(field);
                if (key.startsWith(prefix)) {
                    staleFields.add(field);
                }
            }
            if (!staleFields.isEmpty()) {
                stringRedisTemplate.opsForHash().delete(REDIS_HASH_KEY, staleFields.toArray());
            }
            List<SysIpAcl> active = aclMapper.selectActiveList(LocalDateTime.now());
            for (SysIpAcl rule : active) {
                String json = objectMapper.writeValueAsString(rule);
                stringRedisTemplate.opsForHash().put(REDIS_HASH_KEY, hashField(rule.getTenantId(), rule.getId()), json);
            }
            stringRedisTemplate.convertAndSend(REDIS_CHANNEL, RELOAD_MESSAGE);
            log.info("租户 {} IP 黑白名单已增量刷新到网关，规则数={}", tenantId, active.size());
        } catch (Exception e) {
            log.error("发布 IP 黑白名单失败", e);
        }
    }

    private void publishAllTenantsOnStartup() {
        try {
            List<SysIpAcl> active = aclMapper.selectAllActiveAcrossTenants(LocalDateTime.now());
            for (SysIpAcl rule : active) {
                String json = objectMapper.writeValueAsString(rule);
                stringRedisTemplate.opsForHash().put(REDIS_HASH_KEY, hashField(rule.getTenantId(), rule.getId()), json);
            }
            stringRedisTemplate.convertAndSend(REDIS_CHANNEL, RELOAD_MESSAGE);
            log.info("启动期全量 IP 黑白名单已发布到 Redis，规则数={}", active.size());
        } catch (Exception e) {
            log.error("启动期发布 IP 黑白名单失败", e);
        }
    }

    private void syncSingleRule(SysIpAcl rule) {
        try {
            String field = hashField(rule.getTenantId(), rule.getId());
            boolean active = Integer.valueOf(0).equals(rule.getDeleted())
                    && "ACTIVE".equalsIgnoreCase(rule.getStatus())
                    && (rule.getExpireAt() == null || rule.getExpireAt().isAfter(LocalDateTime.now()));
            if (active) {
                String json = objectMapper.writeValueAsString(rule);
                stringRedisTemplate.opsForHash().put(REDIS_HASH_KEY, field, json);
            } else {
                stringRedisTemplate.opsForHash().delete(REDIS_HASH_KEY, field);
            }
            stringRedisTemplate.convertAndSend(REDIS_CHANNEL, RELOAD_MESSAGE);
        } catch (Exception e) {
            log.error("增量同步单条 IP 黑白名单失败: id={}", rule.getId(), e);
        }
    }

    private void removeRuleFromGateway(Long tenantId, Long ruleId) {
        try {
            stringRedisTemplate.opsForHash().delete(REDIS_HASH_KEY, hashField(tenantId, ruleId));
            stringRedisTemplate.convertAndSend(REDIS_CHANNEL, RELOAD_MESSAGE);
        } catch (Exception e) {
            log.error("从网关移除 IP 黑白名单失败: id={}", ruleId, e);
        }
    }

    private String hashField(Long tenantId, Long ruleId) {
        long safeTenant = tenantId != null ? tenantId : 100000L;
        return safeTenant + ":" + ruleId;
    }

    private void validate(SysIpAcl rule) {
        if (rule == null) {
            throw new IllegalArgumentException("规则不能为空");
        }
        if (!StringUtils.hasText(rule.getRuleCode()) || !StringUtils.hasText(rule.getRuleName())) {
            throw new IllegalArgumentException("规则编码与名称必填");
        }
        if (!StringUtils.hasText(rule.getIpPattern())) {
            throw new IllegalArgumentException("IP 表达式必填");
        }
        if (!StringUtils.hasText(rule.getMode())
                || (!"BLACK".equalsIgnoreCase(rule.getMode()) && !"WHITE".equalsIgnoreCase(rule.getMode()))) {
            throw new IllegalArgumentException("名单类型必须为 BLACK 或 WHITE");
        }
        if (!StringUtils.hasText(rule.getRuleType())) {
            rule.setRuleType("EXACT");
        }
        if (!StringUtils.hasText(rule.getStatus())) {
            rule.setStatus("ACTIVE");
        }
        if (rule.getPriority() == null) {
            rule.setPriority(100);
        }
        if (rule.getTenantId() == null) {
            rule.setTenantId(UserContext.getTenantId() != null ? UserContext.getTenantId() : 100000L);
        }
    }

    private SysIpAcl toEntity(SysIpAclSaveDTO dto) {
        SysIpAcl entity = new SysIpAcl();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    private SysIpAclVO toVO(SysIpAcl entity) {
        SysIpAclVO vo = new SysIpAclVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
