package com.cloudflow.hr.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.hr.domain.dto.HrHeadcountPayload;
import com.cloudflow.hr.domain.dto.HrJobLevelPayload;
import com.cloudflow.hr.domain.dto.HrPositionFamilyPayload;
import com.cloudflow.hr.domain.dto.HrPositionPayload;
import com.cloudflow.hr.domain.dto.organization.HrOrganizationCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrHeadcount;
import com.cloudflow.hr.domain.entity.HrJobLevel;
import com.cloudflow.hr.domain.entity.HrPosition;
import com.cloudflow.hr.domain.entity.HrPositionFamily;
import com.cloudflow.hr.domain.vo.organization.HrHeadcountStatisticsVO;
import com.cloudflow.hr.domain.vo.organization.HrHeadcountVO;
import com.cloudflow.hr.domain.vo.organization.HrJobLevelVO;
import com.cloudflow.hr.domain.vo.organization.HrPositionFamilyVO;
import com.cloudflow.hr.domain.vo.organization.HrPositionVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrHeadcountMapper;
import com.cloudflow.hr.mapper.HrJobLevelMapper;
import com.cloudflow.hr.mapper.HrPositionFamilyMapper;
import com.cloudflow.hr.mapper.HrPositionMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * HR 组织职级、岗位与编制服务（纯强类型实现，零反射）。
 */
@Service
@RequiredArgsConstructor
public class HrOrganizationService {

    private final HrPositionFamilyMapper familyMapper;
    private final HrJobLevelMapper levelMapper;
    private final HrPositionMapper positionMapper;
    private final HrHeadcountMapper headcountMapper;
    private final HrDomainGuardService guardService;
    private final ObjectMapper objectMapper;

    public List<HrPositionFamilyVO> listFamilies(HrOrganizationCommonQueryDTO query) {
        Integer status = parseInteger(query == null ? null : query.getStatus());
        List<HrPositionFamily> rows = familyMapper.selectFiltered(
                guardService.currentTenantId(),
                query == null ? null : query.getKeyword(),
                status);
        List<HrPositionFamilyVO> result = new ArrayList<>(rows.size());
        for (HrPositionFamily row : rows) {
            result.add(objectMapper.convertValue(row, HrPositionFamilyVO.class));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createFamily(HrPositionFamilyPayload payload) {
        if (payload == null || !StringUtils.hasText(payload.getFamilyCode()) || !StringUtils.hasText(payload.getFamilyName())) {
            throw new HrBusinessException("INVALID_PARAMETER", "职族编码与名称不能为空");
        }
        HrPositionFamily entity = objectMapper.convertValue(payload, HrPositionFamily.class);
        entity.setId(null);
        entity.setTenantId(guardService.currentTenantId());
        if (entity.getStatus() == null) {
            entity.setStatus(1);
        }
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(0);
        }
        entity.setVersion(0);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        familyMapper.insert(entity);
        guardService.writeAuditLog("hr_position_family", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateFamily(Long id, HrPositionFamilyPayload payload) {
        HrPositionFamily existing = requireFamily(id);
        HrPositionFamily before = objectMapper.convertValue(existing, HrPositionFamily.class);
        if (payload.getFamilyCode() != null) {
            existing.setFamilyCode(payload.getFamilyCode());
        }
        if (payload.getFamilyName() != null) {
            existing.setFamilyName(payload.getFamilyName());
        }
        if (payload.getDescription() != null) {
            existing.setDescription(payload.getDescription());
        }
        if (payload.getSortOrder() != null) {
            existing.setSortOrder(payload.getSortOrder());
        }
        if (payload.getStatus() != null) {
            existing.setStatus(payload.getStatus());
        }
        existing.setUpdateTime(LocalDateTime.now());
        if (familyMapper.updateById(existing) != 1) {
            throw new HrBusinessException("CONFLICT", "职族已被并发修改，请刷新后重试");
        }
        guardService.writeAuditLog("hr_position_family", id, "UPDATE", before, existing);
    }

    @Audit(name = "删除职位族", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteFamily(Long id) {
        HrPositionFamily existing = requireFamily(id);
        familyMapper.deleteById(id);
        guardService.writeAuditLog("hr_position_family", id, "DELETE", existing, null);
    }

    public List<HrJobLevelVO> listLevels(HrOrganizationCommonQueryDTO query) {
        Integer status = parseInteger(query == null ? null : query.getStatus());
        List<HrJobLevel> rows = levelMapper.selectFiltered(
                guardService.currentTenantId(),
                query == null ? null : query.getKeyword(),
                query == null ? null : query.getSequenceType(),
                status);
        List<HrJobLevelVO> result = new ArrayList<>(rows.size());
        for (HrJobLevel row : rows) {
            result.add(objectMapper.convertValue(row, HrJobLevelVO.class));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createLevel(HrJobLevelPayload payload) {
        if (payload == null || !StringUtils.hasText(payload.getLevelCode()) || !StringUtils.hasText(payload.getLevelName())) {
            throw new HrBusinessException("INVALID_PARAMETER", "职级编码与名称不能为空");
        }
        HrJobLevel entity = objectMapper.convertValue(payload, HrJobLevel.class);
        entity.setId(null);
        entity.setTenantId(guardService.currentTenantId());
        if (entity.getStatus() == null) {
            entity.setStatus(1);
        }
        if (entity.getLevelRank() == null) {
            entity.setLevelRank(1);
        }
        entity.setVersion(0);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        levelMapper.insert(entity);
        guardService.writeAuditLog("hr_job_level", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateLevel(Long id, HrJobLevelPayload payload) {
        HrJobLevel existing = requireLevel(id);
        HrJobLevel before = objectMapper.convertValue(existing, HrJobLevel.class);
        if (payload.getLevelCode() != null) {
            existing.setLevelCode(payload.getLevelCode());
        }
        if (payload.getLevelName() != null) {
            existing.setLevelName(payload.getLevelName());
        }
        if (payload.getLevelSeries() != null) {
            existing.setLevelSeries(payload.getLevelSeries());
        }
        if (payload.getLevelRank() != null) {
            existing.setLevelRank(payload.getLevelRank());
        }
        if (payload.getDescription() != null) {
            existing.setDescription(payload.getDescription());
        }
        if (payload.getStatus() != null) {
            existing.setStatus(payload.getStatus());
        }
        existing.setUpdateTime(LocalDateTime.now());
        if (levelMapper.updateById(existing) != 1) {
            throw new HrBusinessException("CONFLICT", "职级已被并发修改，请刷新后重试");
        }
        guardService.writeAuditLog("hr_job_level", id, "UPDATE", before, existing);
    }

    @Audit(name = "删除职级定义", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteLevel(Long id) {
        HrJobLevel existing = requireLevel(id);
        levelMapper.deleteById(id);
        guardService.writeAuditLog("hr_job_level", id, "DELETE", existing, null);
    }

    public List<HrPositionVO> listPositions(HrOrganizationCommonQueryDTO query) {
        Integer status = parseInteger(query == null ? null : query.getStatus());
        List<HrPosition> rows = positionMapper.selectFiltered(
                guardService.currentTenantId(),
                query == null ? null : query.getKeyword(),
                query == null ? null : query.getFamilyId(),
                query == null ? null : query.getLevelId(),
                status);
        List<HrPositionVO> result = new ArrayList<>(rows.size());
        for (HrPosition row : rows) {
            result.add(objectMapper.convertValue(row, HrPositionVO.class));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createPosition(HrPositionPayload payload) {
        if (payload == null || !StringUtils.hasText(payload.getPositionCode()) || !StringUtils.hasText(payload.getPositionName())) {
            throw new HrBusinessException("INVALID_PARAMETER", "职位编码与名称不能为空");
        }
        HrPosition entity = objectMapper.convertValue(payload, HrPosition.class);
        entity.setId(null);
        entity.setTenantId(guardService.currentTenantId());
        if (entity.getStatus() == null) {
            entity.setStatus(1);
        }
        entity.setVersion(0);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        positionMapper.insert(entity);
        guardService.writeAuditLog("hr_position", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updatePosition(Long id, HrPositionPayload payload) {
        HrPosition existing = requirePosition(id);
        HrPosition before = objectMapper.convertValue(existing, HrPosition.class);
        if (payload.getPositionCode() != null) {
            existing.setPositionCode(payload.getPositionCode());
        }
        if (payload.getPositionName() != null) {
            existing.setPositionName(payload.getPositionName());
        }
        if (payload.getFamilyId() != null) {
            existing.setFamilyId(payload.getFamilyId());
        }
        if (payload.getLevelId() != null) {
            existing.setLevelId(payload.getLevelId());
        }
        if (payload.getPostId() != null) {
            existing.setPostId(payload.getPostId());
        }
        if (payload.getJobDescription() != null) {
            existing.setJobDescription(payload.getJobDescription());
        }
        if (payload.getRequirements() != null) {
            existing.setRequirements(payload.getRequirements());
        }
        if (payload.getStatus() != null) {
            existing.setStatus(payload.getStatus());
        }
        existing.setUpdateTime(LocalDateTime.now());
        if (positionMapper.updateById(existing) != 1) {
            throw new HrBusinessException("CONFLICT", "职位已被并发修改，请刷新后重试");
        }
        guardService.writeAuditLog("hr_position", id, "UPDATE", before, existing);
    }

    @Audit(name = "删除岗位定义", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deletePosition(Long id) {
        HrPosition existing = requirePosition(id);
        positionMapper.deleteById(id);
        guardService.writeAuditLog("hr_position", id, "DELETE", existing, null);
    }

    public List<HrHeadcountVO> listHeadcounts(HrOrganizationCommonQueryDTO query) {
        String targetType = null;
        Long targetId = null;
        if (query != null && query.getDeptId() != null) {
            targetType = "DEPT";
            targetId = query.getDeptId();
        } else if (query != null && query.getPositionId() != null) {
            targetType = "POSITION";
            targetId = query.getPositionId();
        }
        List<HrHeadcount> rows = headcountMapper.selectFiltered(
                guardService.currentTenantId(),
                query == null ? null : query.getKeyword(),
                targetType,
                targetId);
        List<HrHeadcountVO> result = new ArrayList<>(rows.size());
        for (HrHeadcount row : rows) {
            result.add(objectMapper.convertValue(row, HrHeadcountVO.class));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createHeadcount(HrHeadcountPayload payload) {
        if (payload == null || !StringUtils.hasText(payload.getTargetType()) || payload.getTargetId() == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "编制目标类型与目标ID不能为空");
        }
        HrHeadcount entity = objectMapper.convertValue(payload, HrHeadcount.class);
        entity.setId(null);
        entity.setTenantId(guardService.currentTenantId());
        int approved = entity.getApprovedCount() == null ? 0 : entity.getApprovedCount();
        int actual = entity.getActualCount() == null ? 0 : entity.getActualCount();
        entity.setApprovedCount(approved);
        entity.setActualCount(actual);
        entity.setVacancyCount(approved - actual);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        headcountMapper.insert(entity);
        guardService.writeAuditLog("hr_headcount", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateHeadcount(Long id, HrHeadcountPayload payload) {
        HrHeadcount existing = requireHeadcount(id);
        HrHeadcount before = objectMapper.convertValue(existing, HrHeadcount.class);
        if (payload.getTargetType() != null) {
            existing.setTargetType(payload.getTargetType());
        }
        if (payload.getTargetId() != null) {
            existing.setTargetId(payload.getTargetId());
        }
        if (payload.getTargetName() != null) {
            existing.setTargetName(payload.getTargetName());
        }
        if (payload.getApprovedCount() != null) {
            existing.setApprovedCount(payload.getApprovedCount());
        }
        if (payload.getActualCount() != null) {
            existing.setActualCount(payload.getActualCount());
        }
        int approved = existing.getApprovedCount() == null ? 0 : existing.getApprovedCount();
        int actual = existing.getActualCount() == null ? 0 : existing.getActualCount();
        existing.setVacancyCount(approved - actual);
        if (payload.getEffectiveDate() != null) {
            existing.setEffectiveDate(payload.getEffectiveDate());
        }
        if (payload.getExpiryDate() != null) {
            existing.setExpiryDate(payload.getExpiryDate());
        }
        existing.setUpdateTime(LocalDateTime.now());
        headcountMapper.updateById(existing);
        guardService.writeAuditLog("hr_headcount", id, "UPDATE", before, existing);
    }

    @Transactional(rollbackFor = Exception.class)
    public void setHeadcountActualCount(Long id, Integer actualCount) {
        HrHeadcount existing = requireHeadcount(id);
        HrHeadcount before = objectMapper.convertValue(existing, HrHeadcount.class);
        int approved = existing.getApprovedCount() == null ? 0 : existing.getApprovedCount();
        int actual = actualCount == null ? 0 : Math.max(0, actualCount);
        existing.setActualCount(actual);
        existing.setVacancyCount(approved - actual);
        existing.setUpdateTime(LocalDateTime.now());
        headcountMapper.updateById(existing);
        guardService.writeAuditLog("hr_headcount", id, "UPDATE_ACTUAL_COUNT", before, existing);
    }

    public HrHeadcountStatisticsVO getHeadcountStatistics(Long id) {
        HrHeadcount existing = requireHeadcount(id);
        int approved = existing.getApprovedCount() == null ? 0 : existing.getApprovedCount();
        int actual = existing.getActualCount() == null ? 0 : existing.getActualCount();
        int vacancy = approved - actual;
        HrHeadcountStatisticsVO vo = objectMapper.convertValue(existing, HrHeadcountStatisticsVO.class);
        vo.setVacancyCount(vacancy);
        vo.setUtilizationRate(approved == 0 ? 0.0D : Math.round((actual * 10000.0D) / approved) / 100.0D);
        return vo;
    }

    public void adjustHeadcountOnEmployeeChange(Long tenantId, Long deptId, Long positionId, int delta) {
        LocalDateTime now = LocalDateTime.now();
        if (deptId != null) {
            headcountMapper.adjustActualCount(tenantId, "DEPT", deptId, delta, now);
        }
        if (positionId != null) {
            headcountMapper.adjustActualCount(tenantId, "POSITION", positionId, delta, now);
        }
    }

    private HrPositionFamily requireFamily(Long id) {
        HrPositionFamily entity = familyMapper.selectOne(new LambdaQueryWrapper<HrPositionFamily>()
                .eq(HrPositionFamily::getTenantId, guardService.currentTenantId())
                .eq(HrPositionFamily::getId, id));
        if (entity == null) {
            throw new HrBusinessException("FAMILY_NOT_FOUND", "职族不存在：" + id);
        }
        return entity;
    }

    private HrJobLevel requireLevel(Long id) {
        HrJobLevel entity = levelMapper.selectOne(new LambdaQueryWrapper<HrJobLevel>()
                .eq(HrJobLevel::getTenantId, guardService.currentTenantId())
                .eq(HrJobLevel::getId, id));
        if (entity == null) {
            throw new HrBusinessException("LEVEL_NOT_FOUND", "职级不存在：" + id);
        }
        return entity;
    }

    private HrPosition requirePosition(Long id) {
        HrPosition entity = positionMapper.selectOne(new LambdaQueryWrapper<HrPosition>()
                .eq(HrPosition::getTenantId, guardService.currentTenantId())
                .eq(HrPosition::getId, id));
        if (entity == null) {
            throw new HrBusinessException("POSITION_NOT_FOUND", "职位不存在：" + id);
        }
        return entity;
    }

    private HrHeadcount requireHeadcount(Long id) {
        HrHeadcount entity = headcountMapper.selectOne(new LambdaQueryWrapper<HrHeadcount>()
                .eq(HrHeadcount::getTenantId, guardService.currentTenantId())
                .eq(HrHeadcount::getId, id));
        if (entity == null) {
            throw new HrBusinessException("HEADCOUNT_NOT_FOUND", "编制记录不存在：" + id);
        }
        return entity;
    }

    private Integer parseInteger(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
