package com.cloudflow.hr.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.hr.domain.dto.labor.HrWorkInjuryRehabilitationDTO;
import com.cloudflow.hr.domain.entity.HrWorkInjuryRehabilitation;
import com.cloudflow.hr.domain.vo.labor.HrWorkInjuryRehabilitationVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrWorkInjuryRehabilitationMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrWorkInjuryAccess;
import com.cloudflow.hr.service.IHrWorkInjuryRehabilitationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrWorkInjuryRehabilitationServiceImpl implements IHrWorkInjuryRehabilitationService {

    private final HrWorkInjuryRehabilitationMapper rehabilitationMapper;
    private final HrWorkInjuryAccess injuryAccess;
    private final HrDomainGuardService guardService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "新增工伤康复", providedSnapshots = true)
    public Long createRehabilitation(Long injuryId, HrWorkInjuryRehabilitationDTO dto) {
        injuryAccess.require(injuryId);
        HrWorkInjuryRehabilitation rehab = new HrWorkInjuryRehabilitation();
        applyDto(rehab, dto);
        rehab.setInjuryId(injuryId);
        rehab.setTenantId(guardService.currentTenantId());
        if (!StringUtils.hasText(rehab.getStatus())) {
            rehab.setStatus("IN_REHAB");
        }
        rehab.setDeleted(0);
        rehab.setVersion(0);
        rehab.setCreateBy(guardService.currentUserName());
        rehab.setUpdateBy(guardService.currentUserName());
        rehab.setCreateTime(LocalDateTime.now());
        rehab.setUpdateTime(LocalDateTime.now());
        rehabilitationMapper.insert(rehab);
        guardService.writeAuditLog("hr_work_injury_rehabilitation", rehab.getId(), "CREATE", null, rehab);
        return rehab.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新工伤康复", providedSnapshots = true)
    public void updateRehabilitation(Long rehabilitationId, HrWorkInjuryRehabilitationDTO dto) {
        HrWorkInjuryRehabilitation existing = requireRecord(rehabilitationId);
        HrWorkInjuryRehabilitation snapshot = new HrWorkInjuryRehabilitation();
        BeanUtils.copyProperties(existing, snapshot);
        applyDto(existing, dto);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (rehabilitationMapper.updateById(existing) != 1) {
            throw new HrBusinessException("WORK_INJURY_RECORD_CONFLICT", "工伤康复记录已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_work_injury_rehabilitation", rehabilitationId, "UPDATE", snapshot, existing);
    }

    @Override
    public List<HrWorkInjuryRehabilitationVO> listByInjury(Long injuryId) {
        injuryAccess.require(injuryId);
        List<HrWorkInjuryRehabilitation> rows = rehabilitationMapper.selectByInjury(guardService.currentTenantId(), injuryId);
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        return rows.stream().map(this::toVO).toList();
    }

    private HrWorkInjuryRehabilitation requireRecord(Long id) {
        HrWorkInjuryRehabilitation record = rehabilitationMapper.selectActiveById(guardService.currentTenantId(), id);
        if (record == null) {
            throw new HrBusinessException("WORK_INJURY_RECORD_NOT_FOUND", "工伤子记录不存在");
        }
        injuryAccess.require(record.getInjuryId());
        return record;
    }

    private void applyDto(HrWorkInjuryRehabilitation target, HrWorkInjuryRehabilitationDTO dto) {
        if (dto.getReturnDate() != null) target.setReturnDate(dto.getReturnDate());
        if (dto.getPositionAdjustment() != null) target.setPositionAdjustment(dto.getPositionAdjustment());
        if (dto.getNewPositionId() != null) target.setNewPositionId(dto.getNewPositionId());
        if (dto.getAbilityAssessment() != null) target.setAbilityAssessment(dto.getAbilityAssessment());
        if (dto.getFollowUpAt() != null) target.setFollowUpAt(dto.getFollowUpAt());
        if (dto.getStatus() != null) target.setStatus(dto.getStatus());
    }

    private HrWorkInjuryRehabilitationVO toVO(HrWorkInjuryRehabilitation entity) {
        HrWorkInjuryRehabilitationVO vo = new HrWorkInjuryRehabilitationVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
