package com.cloudflow.hr.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.hr.domain.dto.labor.HrWorkInjuryInvestigationDTO;
import com.cloudflow.hr.domain.entity.HrWorkInjuryInvestigation;
import com.cloudflow.hr.domain.vo.labor.HrWorkInjuryInvestigationVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrWorkInjuryInvestigationMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrWorkInjuryAccess;
import com.cloudflow.hr.service.IHrWorkInjuryInvestigationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrWorkInjuryInvestigationServiceImpl implements IHrWorkInjuryInvestigationService {

    private final HrWorkInjuryInvestigationMapper investigationMapper;
    private final HrWorkInjuryAccess injuryAccess;
    private final HrDomainGuardService guardService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "新增工伤调查", providedSnapshots = true)
    public Long createInvestigation(Long injuryId, HrWorkInjuryInvestigationDTO dto) {
        injuryAccess.require(injuryId);
        HrWorkInjuryInvestigation investigation = new HrWorkInjuryInvestigation();
        applyDto(investigation, dto);
        investigation.setInjuryId(injuryId);
        investigation.setTenantId(guardService.currentTenantId());
        investigation.setDeleted(0);
        investigation.setCreateBy(guardService.currentUserName());
        investigation.setUpdateBy(guardService.currentUserName());
        investigation.setCreateTime(LocalDateTime.now());
        investigation.setUpdateTime(LocalDateTime.now());
        investigationMapper.insert(investigation);
        guardService.writeAuditLog("hr_work_injury_investigation", investigation.getId(), "CREATE", null, investigation);
        return investigation.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新工伤调查", providedSnapshots = true)
    public void updateInvestigation(Long investigationId, HrWorkInjuryInvestigationDTO dto) {
        HrWorkInjuryInvestigation existing = requireRecord(investigationId);
        HrWorkInjuryInvestigation snapshot = new HrWorkInjuryInvestigation();
        BeanUtils.copyProperties(existing, snapshot);
        applyDto(existing, dto);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        if (investigationMapper.updateById(existing) != 1) {
            throw new HrBusinessException("WORK_INJURY_RECORD_CONFLICT", "工伤调查记录已变更，请刷新后重试");
        }
        guardService.writeAuditLog("hr_work_injury_investigation", investigationId, "UPDATE", snapshot, existing);
    }

    @Override
    public List<HrWorkInjuryInvestigationVO> listByInjury(Long injuryId) {
        injuryAccess.require(injuryId);
        List<HrWorkInjuryInvestigation> rows = investigationMapper.selectByInjury(guardService.currentTenantId(), injuryId);
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        return rows.stream().map(this::toVO).toList();
    }

    private HrWorkInjuryInvestigation requireRecord(Long id) {
        HrWorkInjuryInvestigation record = investigationMapper.selectActiveById(guardService.currentTenantId(), id);
        if (record == null) {
            throw new HrBusinessException("WORK_INJURY_RECORD_NOT_FOUND", "工伤子记录不存在");
        }
        injuryAccess.require(record.getInjuryId());
        return record;
    }

    private void applyDto(HrWorkInjuryInvestigation target, HrWorkInjuryInvestigationDTO dto) {
        if (dto.getInvestigatorId() != null) target.setInvestigatorId(dto.getInvestigatorId());
        if (dto.getInvestigationDate() != null) target.setInvestigationDate(dto.getInvestigationDate());
        if (dto.getScenePhotos() != null) target.setScenePhotos(dto.getScenePhotos());
        if (dto.getWitnessStatements() != null) target.setWitnessStatements(dto.getWitnessStatements());
        if (dto.getConclusion() != null) target.setConclusion(dto.getConclusion());
        if (dto.getResponsibilityType() != null) target.setResponsibilityType(dto.getResponsibilityType());
    }

    private HrWorkInjuryInvestigationVO toVO(HrWorkInjuryInvestigation entity) {
        HrWorkInjuryInvestigationVO vo = new HrWorkInjuryInvestigationVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
