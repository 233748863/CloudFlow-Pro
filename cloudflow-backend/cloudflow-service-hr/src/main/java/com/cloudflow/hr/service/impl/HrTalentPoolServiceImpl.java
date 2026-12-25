package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.hr.domain.dto.talent.HrTalentPoolDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentPoolQueryDTO;
import com.cloudflow.hr.domain.entity.HrTalentPool;
import com.cloudflow.hr.domain.entity.HrTalentPoolMember;
import com.cloudflow.hr.domain.vo.talent.HrTalentPoolListVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentPoolMemberVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrTalentPoolMapper;
import com.cloudflow.hr.mapper.HrTalentPoolMemberMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrHException;
import com.cloudflow.hr.service.IHrTalentPoolService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrTalentPoolServiceImpl implements IHrTalentPoolService {

    private static final String DEFAULT_HIPO_POOL_NO = "HIPO_DEFAULT";

    private final HrTalentPoolMapper poolMapper;
    private final HrTalentPoolMemberMapper memberMapper;
    private final HrDomainGuardService guardService;

    @Override
    @Audit(name = "新增人才池", providedSnapshots = true)
    @Transactional(rollbackFor = Exception.class)
    public Long createPool(HrTalentPoolDTO dto) {
        HrTalentPool pool = new HrTalentPool();
        applyPoolDto(pool, dto);
        pool.setTenantId(guardService.currentTenantId());
        pool.setStatus(StringUtils.hasText(pool.getStatus()) ? pool.getStatus() : "ACTIVE");
        pool.setDeleted(0);
        pool.setCreateBy(guardService.currentUserName());
        pool.setUpdateBy(guardService.currentUserName());
        pool.setCreateTime(LocalDateTime.now());
        pool.setUpdateTime(LocalDateTime.now());
        if (!StringUtils.hasText(pool.getPoolNo())) {
            pool.setPoolNo("POOL-" + System.currentTimeMillis());
        }
        poolMapper.insert(pool);
        guardService.writeAuditLog("hr_talent_pool", pool.getId(), "CREATE", null, pool);
        return pool.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新人才池", providedSnapshots = true)
    public void updatePool(Long poolId, HrTalentPoolDTO dto) {
        HrTalentPool existing = requirePool(poolId);
        HrTalentPool snapshot = new HrTalentPool();
        BeanUtils.copyProperties(existing, snapshot);
        applyPoolDto(existing, dto);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (poolMapper.updateById(existing) != 1) {
            throw HrHException.conflict("UPDATE_CONFLICT", "人才池已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_talent_pool", poolId, "UPDATE", snapshot, existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "删除人才池", providedSnapshots = true, highRisk = true)
    public void deletePool(Long poolId) {
        HrTalentPool existing = findPool(poolId);
        if (existing == null) {
            return;
        }
        HrTalentPool snapshot = new HrTalentPool();
        BeanUtils.copyProperties(existing, snapshot);
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (poolMapper.updateById(existing) != 1) {
            throw HrHException.conflict("DELETE_CONFLICT", "人才池已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_talent_pool", poolId, "DELETE", snapshot, null);
    }

    @Override
    public PageResult<HrTalentPoolListVO> pagePools(HrTalentPoolQueryDTO query) {
        int pageNum = (query == null || query.getPageNum() == null || query.getPageNum() < 1) ? 1 : query.getPageNum();
        int pageSize = (query == null || query.getPageSize() == null || query.getPageSize() < 1)
                ? 20 : Math.min(query.getPageSize(), 200);
        IPage<HrTalentPool> page = poolMapper.selectPoolPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                trimOrNull(query == null ? null : query.getKeyword()),
                trimOrNull(query == null ? null : query.getPoolType()),
                trimOrNull(query == null ? null : query.getStatus()),
                query == null ? null : query.getOwnerId());
        List<HrTalentPoolListVO> items = page.getRecords().stream().map(this::toListVO).toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrTalentPool getOrCreateDefaultHipoPool(Long tenantId) {
        long tid = tenantId == null ? guardService.currentTenantId() : tenantId;
        HrTalentPool pool = poolMapper.selectByPoolNo(tid, DEFAULT_HIPO_POOL_NO);
        if (pool != null) {
            return pool;
        }
        pool = new HrTalentPool();
        pool.setTenantId(tid);
        pool.setPoolNo(DEFAULT_HIPO_POOL_NO);
        pool.setPoolName("默认高潜人才池");
        pool.setPoolType("HIPO");
        pool.setDescription("盘点发布回调自动入池：grid_cell ∈ {1,4}");
        pool.setStatus("ACTIVE");
        pool.setDeleted(0);
        pool.setCreateBy(guardService.currentUserName());
        pool.setUpdateBy(guardService.currentUserName());
        pool.setCreateTime(LocalDateTime.now());
        pool.setUpdateTime(LocalDateTime.now());
        poolMapper.insert(pool);
        return pool;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void joinPool(Long poolId, Long employeeId, Long sourceReviewId) {
        long tid = guardService.currentTenantId();
        HrTalentPoolMember existing = memberMapper.selectByPoolAndEmployee(tid, poolId, employeeId);
        if (existing != null) {
            if ("IN".equals(existing.getStatus())) {
                return;
            }
            UpdateWrapper<HrTalentPoolMember> uw = new UpdateWrapper<>();
            uw.eq("id", existing.getId()).eq("tenant_id", tid)
                    .set("status", "IN")
                    .set("joined_at", LocalDateTime.now())
                    .set("joined_review_id", sourceReviewId)
                    .set("exit_at", null)
                    .set("exit_reason", null)
                    .set("update_by", guardService.currentUserName())
                    .set("update_time", LocalDateTime.now());
            memberMapper.update(null, uw);
            return;
        }
        HrTalentPoolMember m = new HrTalentPoolMember();
        m.setTenantId(tid);
        m.setPoolId(poolId);
        m.setEmployeeId(employeeId);
        m.setJoinedAt(LocalDateTime.now());
        m.setJoinedReviewId(sourceReviewId);
        m.setStatus("IN");
        m.setDeleted(0);
        m.setCreateBy(guardService.currentUserName());
        m.setUpdateBy(guardService.currentUserName());
        m.setCreateTime(LocalDateTime.now());
        m.setUpdateTime(LocalDateTime.now());
        memberMapper.insert(m);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void exitPool(Long poolId, Long employeeId, String reason) {
        HrTalentPoolMember existing = memberMapper.selectByPoolAndEmployee(
                guardService.currentTenantId(), poolId, employeeId);
        if (existing == null) {
            throw new HrBusinessException("MEMBER_NOT_FOUND",
                    "人才池成员不存在：poolId=" + poolId + ", employeeId=" + employeeId);
        }
        existing.setStatus("OUT");
        existing.setExitAt(LocalDateTime.now());
        existing.setExitReason(StringUtils.hasText(reason) ? reason : "MANUAL");
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        memberMapper.updateById(existing);
    }

    @Override
    public List<HrTalentPoolMemberVO> listMembers(Long poolId) {
        return memberMapper.selectByPoolAndStatus(guardService.currentTenantId(), poolId, "IN")
                .stream()
                .map(this::toMemberVO)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void joinDefaultHipoPool(Long tenantId, Long employeeId, Long sourceReviewId) {
        HrTalentPool pool = getOrCreateDefaultHipoPool(tenantId);
        joinPool(pool.getId(), employeeId, sourceReviewId);
    }

    private HrTalentPool findPool(Long poolId) {
        if (poolId == null) {
            return null;
        }
        HrTalentPool pool = poolMapper.selectById(poolId);
        if (pool == null || Integer.valueOf(1).equals(pool.getDeleted())
                || !Objects.equals(pool.getTenantId(), guardService.currentTenantId())) {
            return null;
        }
        return pool;
    }

    private HrTalentPool requirePool(Long poolId) {
        HrTalentPool pool = findPool(poolId);
        if (pool == null) {
            throw new HrBusinessException("POOL_NOT_FOUND", "人才池不存在：" + poolId);
        }
        return pool;
    }

    private void applyPoolDto(HrTalentPool target, HrTalentPoolDTO dto) {
        if (dto.getPoolNo() != null) target.setPoolNo(dto.getPoolNo());
        if (dto.getPoolName() != null) target.setPoolName(dto.getPoolName());
        if (dto.getPoolType() != null) target.setPoolType(dto.getPoolType());
        if (dto.getDescription() != null) target.setDescription(dto.getDescription());
        if (dto.getOwnerId() != null) target.setOwnerId(dto.getOwnerId());
        if (dto.getStatus() != null) target.setStatus(dto.getStatus());
    }

    private HrTalentPoolListVO toListVO(HrTalentPool entity) {
        HrTalentPoolListVO vo = new HrTalentPoolListVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private HrTalentPoolMemberVO toMemberVO(HrTalentPoolMember entity) {
        HrTalentPoolMemberVO vo = new HrTalentPoolMemberVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private String trimOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
