package com.cloudflow.auth.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysUserBlacklist;
import com.cloudflow.auth.domain.dto.SysUserBlacklistSaveDTO;
import com.cloudflow.auth.domain.vo.SysUserBlacklistVO;
import com.cloudflow.auth.mapper.SysUserBlacklistMapper;
import com.cloudflow.auth.service.ISysUserBlacklistService;
import com.cloudflow.auth.service.UserSessionRevoker;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 用户黑名单服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysUserBlacklistServiceImpl implements ISysUserBlacklistService {

    public static final String REDIS_KEY_PREFIX = "acl:user:black:";
    private static final Duration DEFAULT_TTL = Duration.ofDays(365);

    private final SysUserBlacklistMapper blacklistMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final UserSessionRevoker userSessionRevoker;

    @Override
    public PageResult<SysUserBlacklistVO> page(String keyword, String status, Integer pageNum, Integer pageSize) {
        int safePage = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int safeSize = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
        Page<SysUserBlacklist> page = blacklistMapper.selectBlacklistPage(new Page<>(safePage, safeSize), keyword, status);
        return new PageResult<>(page.getRecords().stream().map(this::toVO).toList(), page.getTotal(), safePage, safeSize);
    }

    @Override
    public SysUserBlacklistVO getById(Long id) {
        if (id == null) {
            return null;
        }
        SysUserBlacklist entity = blacklistMapper.selectById(id);
        return entity == null ? null : toVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean ban(SysUserBlacklistSaveDTO dto) {
        SysUserBlacklist rule = toEntity(dto);
        validate(rule);
        rule.setStatus("ACTIVE");
        rule.setDeleted(0);
        if (UserContext.getUserId() != null) {
            rule.setOpUserId(UserContext.getUserId());
        }
        rule.setOpUserName(UserContext.getUserName());
        rule.setCreateBy(UserContext.getUserName());
        rule.setUpdateBy(UserContext.getUserName());
        int inserted = blacklistMapper.insert(rule);
        if (inserted > 0) {
            writeToRedis(rule);
            userSessionRevoker.revokeByUserId(rule.getUserId());
        }
        return inserted > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(SysUserBlacklistSaveDTO dto) {
        if (dto == null || dto.getId() == null) {
            throw new IllegalArgumentException("ID 必填");
        }
        SysUserBlacklist exist = blacklistMapper.selectById(dto.getId());
        if (exist == null) {
            throw new IllegalArgumentException("黑名单记录不存在");
        }
        BeanUtils.copyProperties(dto, exist, "id", "tenantId", "deleted", "createBy", "createTime");
        exist.setUpdateBy(UserContext.getUserName());
        exist.setUpdateTime(LocalDateTime.now());
        int updated = blacklistMapper.updateById(exist);
        if (updated > 0) {
            if ("ACTIVE".equalsIgnoreCase(exist.getStatus())) {
                writeToRedis(exist);
                userSessionRevoker.revokeByUserId(exist.getUserId());
            } else {
                stringRedisTemplate.delete(REDIS_KEY_PREFIX + exist.getUserId());
            }
        }
        return updated > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "删除用户黑名单", highRisk = true)
    public boolean remove(Long id) {
        if (id == null) {
            return false;
        }
        SysUserBlacklist exist = blacklistMapper.selectById(id);
        if (exist == null) {
            return false;
        }
        exist.setDeleted(1);
        exist.setUpdateBy(UserContext.getUserName());
        exist.setUpdateTime(LocalDateTime.now());
        int updated = blacklistMapper.updateById(exist);
        if (updated > 0) {
            stringRedisTemplate.delete(REDIS_KEY_PREFIX + exist.getUserId());
        }
        return updated > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unban(Long id) {
        if (id == null) {
            return false;
        }
        SysUserBlacklist exist = blacklistMapper.selectById(id);
        if (exist == null) {
            return false;
        }
        exist.setStatus("INACTIVE");
        exist.setUpdateBy(UserContext.getUserName());
        exist.setUpdateTime(LocalDateTime.now());
        int updated = blacklistMapper.updateById(exist);
        if (updated > 0) {
            stringRedisTemplate.delete(REDIS_KEY_PREFIX + exist.getUserId());
        }
        return updated > 0;
    }

    @Override
    public boolean isBanned(Long userId) {
        if (userId == null) {
            return false;
        }
        Boolean hit = stringRedisTemplate.hasKey(REDIS_KEY_PREFIX + userId);
        if (Boolean.TRUE.equals(hit)) {
            return true;
        }
        return blacklistMapper.countActiveBan(userId, LocalDateTime.now()) > 0;
    }

    private void writeToRedis(SysUserBlacklist rule) {
        if (rule == null || rule.getUserId() == null) {
            return;
        }
        Duration ttl = DEFAULT_TTL;
        if (rule.getExpireAt() != null) {
            long seconds = rule.getExpireAt().atZone(ZoneId.systemDefault()).toEpochSecond()
                    - LocalDateTime.now().atZone(ZoneId.systemDefault()).toEpochSecond();
            if (seconds <= 0) {
                stringRedisTemplate.delete(REDIS_KEY_PREFIX + rule.getUserId());
                return;
            }
            ttl = Duration.ofSeconds(seconds);
        }
        stringRedisTemplate.opsForValue().set(REDIS_KEY_PREFIX + rule.getUserId(),
                rule.getReason() == null ? "" : rule.getReason(), ttl);
    }

    private void validate(SysUserBlacklist rule) {
        if (rule == null || rule.getUserId() == null) {
            throw new IllegalArgumentException("被拉黑用户 ID 必填");
        }
        if (rule.getTenantId() == null) {
            rule.setTenantId(UserContext.getTenantId());
        }
        if (rule.getTenantId() == null) {
            throw new IllegalArgumentException("租户上下文缺失");
        }
    }

    private SysUserBlacklist toEntity(SysUserBlacklistSaveDTO dto) {
        SysUserBlacklist entity = new SysUserBlacklist();
        if (dto != null) {
            BeanUtils.copyProperties(dto, entity);
        }
        return entity;
    }

    private SysUserBlacklistVO toVO(SysUserBlacklist entity) {
        SysUserBlacklistVO vo = new SysUserBlacklistVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
